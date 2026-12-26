package com.zhao.pocketdeck;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.text.format.Formatter;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.app.NotificationChannel;
import android.app.NotificationManager;

import androidx.annotation.IntRange;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;

import com.google.android.material.navigation.NavigationView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.zhao.pocketdeck.FileManagerFragment;
import com.zhao.pocketdeck.R;
import com.zhao.pocketdeck.core.Callback;
import com.zhao.pocketdeck.core.ImageUtils;
import com.zhao.pocketdeck.core.PreloaderDialog;
import com.zhao.pocketdeck.container.ContainerManager;
import com.zhao.pocketdeck.container.Shortcut;
import com.zhao.pocketdeck.ui.container.ContainerCreateComposeFragment;
import com.zhao.pocketdeck.core.WineThemeManager;
import com.zhao.pocketdeck.xenvironment.ImageFsInstaller;
import com.zhao.pocketdeck.services.NotificationService;

import java.io.File;
import java.util.List;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {
    public static final @IntRange(from = 1, to = 19) byte CONTAINER_PATTERN_COMPRESSION_LEVEL = 9;
    public static final int PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE = 500;
    public static final int PERMISSION_POST_NOTIFICATIONS_REQUEST_CODE = 501;
    public static final byte OPEN_FILE_REQUEST_CODE = 2;
    public static final byte EDIT_INPUT_CONTROLS_REQUEST_CODE = 3;
    public static final byte OPEN_DIRECTORY_REQUEST_CODE = 4;
    public static final byte OPEN_IMAGE_REQUEST_CODE = 5;
    public static final String NOTIFICATION_CHANNEL_ID = "Winlator";
    public static final int NOTIFICATION_ID = 100;
    private static final String ORIENTATION_MODE_AUTO = "auto";
    private static final String ORIENTATION_MODE_VERTICAL = "vertical";
    private static final String ORIENTATION_MODE_HORIZONTAL = "horizontal";
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private BottomNavigationView bottomNavigation;
    private boolean bottomBarDestinationHome;
    private View mainToolbar;
    public final PreloaderDialog preloaderDialog = new PreloaderDialog(this);
    private boolean editInputControls = false;
    private int selectedProfileId;
    private Intent notificationService;
    private SharedPreferences sharedPreferences;
    private ContainerManager containerManager;
    private boolean isDarkMode;
    private boolean syncingBottomNavigation;
    private boolean orientationLocked;
    private String orientationMode = ORIENTATION_MODE_AUTO;
    private static final String PREF_ORIENTATION_LOCKED = "library_orientation_locked";
    private static final String PREF_ORIENTATION_MODE = "library_orientation_mode";

    // Input Controls controller test: while its dialog is open, gamepad events feed a throwaway
    // controller that only drives the visualizer, and are consumed so they can't navigate the UI.
    private final com.zhao.pocketdeck.inputcontrols.ExternalController controllerTestController =
            new com.zhao.pocketdeck.inputcontrols.ExternalController();
    private boolean controllerTestGuideDown;
    private int controllerTestLastDeviceId = -1;

    private boolean controllerTestArmed() {
        return com.zhao.pocketdeck.ui.controllertest.ControllerTestBus.active;
    }

    private void createNotificationChannel() {
        String name = "Winlator";
        String description = com.zhao.pocketdeck.ui.UiStrings.get(com.zhao.pocketdeck.R.string.ui_winlator_xserver_messages);
        int importance = NotificationManager.IMPORTANCE_LOW;
        NotificationChannel channel = new NotificationChannel(NOTIFICATION_CHANNEL_ID, name, importance);
        channel.setDescription(description);
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        notificationManager.createNotificationChannel(channel);
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.zhao.pocketdeck.stores.StoreSessions.resumeForLibrary();
    }

    @Override
    public boolean dispatchGenericMotionEvent(android.view.MotionEvent event) {
        int src = event.getSource();
        boolean joystickish =
                (src & android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK ||
                (src & android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD;
        if (controllerTestArmed() && joystickish
                && com.zhao.pocketdeck.inputcontrols.ExternalController.isGameController(event.getDevice())) {
            controllerTestController.updateStateFromMotionEvent(event);
            controllerTestPublishSnapshot(event.getDevice());
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (controllerTestArmed()
                && com.zhao.pocketdeck.inputcontrols.ExternalController.isGameController(event.getDevice())) {
            if (event.getRepeatCount() == 0) controllerTestController.updateStateFromKeyEvent(event);
            int kc = event.getKeyCode();
            if (kc == android.view.KeyEvent.KEYCODE_BUTTON_MODE || kc == android.view.KeyEvent.KEYCODE_HOME) {
                controllerTestGuideDown = event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            }
            controllerTestPublishSnapshot(event.getDevice());
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void controllerTestPublishSnapshot(android.view.InputDevice device) {
        com.zhao.pocketdeck.inputcontrols.GamepadState st = controllerTestController.state;
        int battery = -1;
        boolean hasVibrator = false;
        if (device != null && Build.VERSION.SDK_INT >= 31) {
            android.os.Vibrator vib = device.getVibrator();
            hasVibrator = vib != null && vib.hasVibrator();
        }
        controllerTestLastDeviceId = device != null ? device.getId() : -1;
        com.zhao.pocketdeck.ui.controllertest.ControllerTestBus.INSTANCE.setSnapshot(
                new com.zhao.pocketdeck.ui.controllertest.ControllerTestSnapshot(
                        st.buttons & 0xFFFF,
                        st.dpad[0], st.dpad[1], st.dpad[2], st.dpad[3],
                        st.thumbLX, st.thumbLY, st.thumbRX, st.thumbRY,
                        st.triggerL, st.triggerR,
                        controllerTestGuideDown,
                        controllerTestLastDeviceId,
                        device != null ? device.getName() : "",
                        com.zhao.pocketdeck.ui.controllertest.ControllerTestVisualizerKt
                                .classifyPadArt(device).ordinal(),
                        battery,
                        hasVibrator,
                        false
                )
        );
    }

    private void controllerTestIdentify() {
        android.os.Vibrator vib = null;
        if (controllerTestLastDeviceId >= 0 && Build.VERSION.SDK_INT >= 31) {
            android.view.InputDevice device = android.view.InputDevice.getDevice(controllerTestLastDeviceId);
            if (device != null) vib = device.getVibrator();
        }
        if (vib == null || !vib.hasVibrator()) {
            vib = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
        }
        if (vib == null || !vib.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= 26) {
            vib.vibrate(android.os.VibrationEffect.createOneShot(400, 255));
        } else {
            vib.vibrate(400);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);

        // Persist the default value on first run so all other components
        // (dialogs, fragments) read the correct value instead of their own default
        if (!sharedPreferences.contains("dark_mode")) {
            sharedPreferences.edit().putBoolean("dark_mode", true).apply();
        }

        isDarkMode = sharedPreferences.getBoolean("dark_mode", true);

        String appTheme = sharedPreferences.getString(
                com.zhao.pocketdeck.ui.BlurHelper.PREF_APP_THEME,
                com.zhao.pocketdeck.ui.BlurHelper.THEME_FROSTED_DARK);
        if (com.zhao.pocketdeck.ui.BlurHelper.THEME_CYBER_NEON.equals(appTheme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            setTheme(R.style.AppTheme_CyberNeon);
        } else if (com.zhao.pocketdeck.ui.BlurHelper.THEME_AURORA_LIGHT.equals(appTheme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            setTheme(R.style.AppTheme_AuroraLight);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            setTheme(R.style.AppTheme_FrostedDark);
        }

        super.onCreate(savedInstanceState);
        // Input Controls controller test bus: reset the throwaway pad on open, drop the snapshot on close.
        com.zhao.pocketdeck.ui.controllertest.ControllerTestBus.onActiveChanged =
                active -> {
                    if (active) {
                        controllerTestController.state.copy(new com.zhao.pocketdeck.inputcontrols.GamepadState());
                        controllerTestController.remappedState.copy(new com.zhao.pocketdeck.inputcontrols.GamepadState());
                        controllerTestGuideDown = false;
                    } else {
                        com.zhao.pocketdeck.ui.controllertest.ControllerTestBus.INSTANCE.setSnapshot(null);
                    }
                };
        com.zhao.pocketdeck.ui.controllertest.ControllerTestBus.onIdentify = this::controllerTestIdentify;
        com.zhao.pocketdeck.ui.UiStrings.install(this);
        com.zhao.pocketdeck.ui.toast.ForegroundActivityTracker.install(getApplication());
        orientationLocked = sharedPreferences.getBoolean(PREF_ORIENTATION_LOCKED, false);
        orientationMode = sharedPreferences.getString(PREF_ORIENTATION_MODE, ORIENTATION_MODE_AUTO);
        if (!ORIENTATION_MODE_VERTICAL.equals(orientationMode) && !ORIENTATION_MODE_HORIZONTAL.equals(orientationMode)) {
            orientationMode = ORIENTATION_MODE_AUTO;
        }
        if (orientationLocked || !ORIENTATION_MODE_AUTO.equals(orientationMode)) applyOrientationMode();
        applyImmersiveMode();

        if (!sharedPreferences.getBoolean(OnboardingActivity.PREF_ONBOARDING_COMPLETE, false)) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        notificationService = new Intent(this, NotificationService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED))
            createNotificationChannel();

        boolean isBigPictureModeEnabled = sharedPreferences.getBoolean("enable_big_picture_mode", false);
        Intent launchIntent = getIntent();
        boolean forceClassic = launchIntent != null && launchIntent.getBooleanExtra("force_classic_ui", false);
        boolean hasExplicitRoute = launchIntent != null && (
                launchIntent.getBooleanExtra("edit_input_controls", false)
                || launchIntent.getIntExtra("selected_menu_item_id", 0) > 0);
        boolean handheldDefault = sharedPreferences.getBoolean(
                com.zhao.pocketdeck.ui.handheld.HandheldHomeActivity.PREF_HANDHELD_MODE_DEFAULT, true);

        if (isBigPictureModeEnabled) {
            Intent intent = new Intent(MainActivity.this, BigPictureActivity.class);
            startActivity(intent);
        } else if (!forceClassic && !hasExplicitRoute && handheldDefault) {
            com.zhao.pocketdeck.xenvironment.ImageFs imageFs = com.zhao.pocketdeck.xenvironment.ImageFs.find(this);
            if (imageFs.isValid() && imageFs.getVersion() >= ImageFsInstaller.LATEST_VERSION) {
                startActivity(new Intent(MainActivity.this, com.zhao.pocketdeck.ui.handheld.HandheldHomeActivity.class));
                overridePendingTransition(0, 0);
                finish();
                return;
            }
        }

        setContentView(R.layout.main_activity);

        drawerLayout = findViewById(R.id.DrawerLayout);
        navigationView = findViewById(R.id.NavigationView);
        navigationView.setNavigationItemSelectedListener(this);
        navigationView.setBackgroundColor(Color.parseColor("#0B0D12"));
        com.zhao.pocketdeck.ui.BlurHelper.applyViewBlur(this, navigationView);
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);

        bottomNavigation = findViewById(R.id.BottomNavigation);
        bottomNavigation.setOnItemSelectedListener(item -> {
            if (syncingBottomNavigation) return true;
            int target;
            if (item.getItemId() == R.id.bottom_nav_library) target = R.id.main_menu_shortcuts;
            else if (item.getItemId() == R.id.bottom_nav_containers) target = R.id.main_menu_containers;
            else if (item.getItemId() == R.id.bottom_nav_controls) target = R.id.main_menu_input_controls;
            else if (item.getItemId() == R.id.bottom_nav_settings) target = R.id.main_menu_settings;
            else return false;
            MenuItem destination = navigationView.getMenu().findItem(target);
            navigationView.setCheckedItem(target);
            return onNavigationItemSelected(destination);
        });
        getSupportFragmentManager().addOnBackStackChangedListener(this::syncBottomBarToCurrentFragment);
        updateStorageFooter();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.BLACK);
            getWindow().setNavigationBarColor(Color.BLACK);
        }

        mainToolbar = findViewById(R.id.Toolbar);
        setSupportActionBar((androidx.appcompat.widget.Toolbar) mainToolbar);
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(false);
        }

        setNavigationViewItemTextColor(navigationView, Color.WHITE);

        File winlatorDir = new File(SettingsFragment.DEFAULT_WINLATOR_PATH);
        if (!winlatorDir.exists())
            winlatorDir.mkdirs();

        containerManager = new ContainerManager(this);

        Intent intent = getIntent();
        editInputControls = intent.getBooleanExtra("edit_input_controls", false);
        if (editInputControls) {
            selectedProfileId = intent.getIntExtra("selected_profile_id", 0);
            if (actionBar != null) {
                actionBar.setDisplayHomeAsUpEnabled(true);
                actionBar.setHomeAsUpIndicator(R.drawable.ui_ic_back);
            }
            onNavigationItemSelected(navigationView.getMenu().findItem(R.id.main_menu_input_controls));
            navigationView.setCheckedItem(R.id.main_menu_input_controls);
        } else {
            int selectedMenuItemId = intent.getIntExtra("selected_menu_item_id", 0);
            int menuItemId;
            if (selectedMenuItemId > 0) {
                menuItemId = selectedMenuItemId;
            } else {
                List<Shortcut> shortcuts = containerManager.loadShortcuts();
                menuItemId = (shortcuts != null && !shortcuts.isEmpty())
                        ? R.id.main_menu_shortcuts
                        : R.id.main_menu_containers;
            }

            if (actionBar != null) actionBar.setDisplayHomeAsUpEnabled(false);
            onNavigationItemSelected(navigationView.getMenu().findItem(menuItemId));
            navigationView.setCheckedItem(menuItemId);
            selectBottomDestination(menuItemId);

            if (!ImageFsInstaller.installIfNeeded(this, () -> requestAppPermissions())) {
                if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                    startForegroundService(notificationService);
            }
        }
    }

    private void updateStorageFooter() {
        TextView storageView = findViewById(R.id.TVStorageUsage);
        ProgressBar storageProgress = findViewById(R.id.PBStorageUsage);
        if (storageView == null || storageProgress == null) return;

        File storageRoot = Environment.getExternalStorageDirectory();
        StatFs statFs = new StatFs(storageRoot.getPath());
        long totalBytes = statFs.getTotalBytes();
        long freeBytes = statFs.getAvailableBytes();
        long usedBytes = Math.max(0, totalBytes - freeBytes);
        int usedPercent = totalBytes > 0 ? Math.min(100, Math.round((usedBytes * 100f) / totalBytes)) : 0;

        storageView.setText(Formatter.formatShortFileSize(this, usedBytes) + " / " + Formatter.formatShortFileSize(this, totalBytes));
        storageProgress.setProgress(usedPercent);
    }

    private void showAllFilesAccessDialog() {
        new AlertDialog.Builder(this)
                .setTitle(com.zhao.pocketdeck.ui.UiStrings.get(com.zhao.pocketdeck.R.string.ui_all_files_access_required))
                .setMessage(com.zhao.pocketdeck.ui.UiStrings.get(com.zhao.pocketdeck.R.string.ui_in_order_to_grant_access_to_additional_storage_devices_such_as_us))
                .setPositiveButton(com.zhao.pocketdeck.ui.UiStrings.get(com.zhao.pocketdeck.R.string.ui_okay), (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                })
                .setNegativeButton(com.zhao.pocketdeck.ui.UiStrings.get(com.zhao.pocketdeck.R.string.cancel), null)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERMISSION_POST_NOTIFICATIONS_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED)
                startForegroundService(notificationService);
        } else if (requestCode == PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED)
                requestAppPermissions();
            else
                finish();
        }
    }

    @Override
    public void onBackPressed() {
        FragmentManager fragmentManager = getSupportFragmentManager();
        if (fragmentManager.getBackStackEntryCount() > 0) {
            fragmentManager.popBackStack();
            return;
        }
        if (editInputControls) {
            super.onBackPressed();
            return;
        }
        finish();
    }

    private void requestAppPermissions() {
        boolean hasWritePermission = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        boolean hasReadPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        boolean hasManageStoragePermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager();
        boolean hasPostNotificationPermission = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;

        if (!hasWritePermission || !hasReadPermission) {
            String[] permissions = new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE};
            ActivityCompat.requestPermissions(this, permissions, PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE);
            return;
        }

        if (!hasPostNotificationPermission) {
            createNotificationChannel();
            String[] permissions = new String[]{Manifest.permission.POST_NOTIFICATIONS};
            ActivityCompat.requestPermissions(this, permissions, PERMISSION_POST_NOTIFICATIONS_REQUEST_CODE);
        }

        if (!hasManageStoragePermission) {
            showAllFilesAccessDialog();
        }
    }

    public boolean isOrientationLocked() {
        return orientationLocked;
    }

    public boolean isVerticalModeEnabled() {
        return ORIENTATION_MODE_VERTICAL.equals(orientationMode);
    }

    public boolean isHorizontalModeEnabled() {
        return ORIENTATION_MODE_HORIZONTAL.equals(orientationMode);
    }

    public boolean toggleOrientationLock() {
        orientationLocked = !orientationLocked;
        if (orientationLocked) orientationMode = ORIENTATION_MODE_AUTO;
        persistOrientationPreferences();
        applyOrientationMode();
        return orientationLocked;
    }

    public boolean toggleVerticalMode() {
        orientationMode = isVerticalModeEnabled() ? ORIENTATION_MODE_AUTO : ORIENTATION_MODE_VERTICAL;
        orientationLocked = false;
        persistOrientationPreferences();
        applyOrientationMode();
        return isVerticalModeEnabled();
    }

    public boolean toggleHorizontalMode() {
        orientationMode = isHorizontalModeEnabled() ? ORIENTATION_MODE_AUTO : ORIENTATION_MODE_HORIZONTAL;
        orientationLocked = false;
        persistOrientationPreferences();
        applyOrientationMode();
        return isHorizontalModeEnabled();
    }

    private void persistOrientationPreferences() {
        sharedPreferences.edit()
                .putBoolean(PREF_ORIENTATION_LOCKED, orientationLocked)
                .putString(PREF_ORIENTATION_MODE, orientationMode)
                .apply();
    }

    private void applyOrientationMode() {
        switch (orientationMode) {
            case ORIENTATION_MODE_VERTICAL:
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                break;
            case ORIENTATION_MODE_HORIZONTAL:
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                break;
            default:
                setRequestedOrientation(orientationLocked
                        ? ActivityInfo.SCREEN_ORIENTATION_LOCKED
                        : ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
                break;
        }
        invalidateOptionsMenu();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        if (menuItem.getItemId() == android.R.id.home) {
            Fragment current = getSupportFragmentManager().findFragmentById(R.id.FLFragmentContainer);
            if (current instanceof com.zhao.pocketdeck.steam.SteamGameDetailFragment
                    || current instanceof GameDetailFragment
                    || current instanceof ContainerCreateComposeFragment) {
                onBackPressed();
                return true;
            }
            if (editInputControls) {
                onBackPressed();
                return true;
            }

            return true;
        } else {
            return super.onOptionsItemSelected(menuItem);
        }
    }

    public void toggleDrawer() {
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.main_menu_handheld) {
            startActivity(new Intent(this, com.zhao.pocketdeck.ui.handheld.HandheldHomeActivity.class));
            return true;
        }
        bottomBarDestinationHome = item.getItemId() == R.id.main_menu_shortcuts;
        setDetailMode(false);
        selectBottomDestination(item.getItemId());
        FragmentManager fragmentManager = getSupportFragmentManager();
        if (fragmentManager.getBackStackEntryCount() > 0) {
            fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        switch (item.getItemId()) {
            case R.id.main_menu_steam:
                com.zhao.pocketdeck.steam.SteamLibrary.showMenu(this);
                break;
            case R.id.main_menu_shortcuts:
                show(new ShortcutsFragment(), false);
                break;
            case R.id.main_menu_containers:
                show(new ContainersFragment(), false);
                break;
            case R.id.main_menu_input_controls:
                show(InputControlsFragment.newInstance(selectedProfileId), false);
                break;
            case R.id.main_menu_file_manager:
                show(new FileManagerFragment(), false);
                break;
            case R.id.main_menu_settings:
                show(new SettingsFragment(), false);
                break;
            case R.id.main_menu_about:
                showAboutDialog();
                break;
        }
        return true;
    }


    private void selectBottomDestination(int menuItemId) {
        if (bottomNavigation == null) return;
        int bottomId = 0;
        if (menuItemId == R.id.main_menu_shortcuts) bottomId = R.id.bottom_nav_library;
        else if (menuItemId == R.id.main_menu_containers) bottomId = R.id.bottom_nav_containers;
        else if (menuItemId == R.id.main_menu_input_controls) bottomId = R.id.bottom_nav_controls;
        else if (menuItemId == R.id.main_menu_settings) bottomId = R.id.bottom_nav_settings;
        if (bottomId != 0 && bottomNavigation.getSelectedItemId() != bottomId) {
            syncingBottomNavigation = true;
            bottomNavigation.setSelectedItemId(bottomId);
            syncingBottomNavigation = false;
        }
    }

    private boolean isLandscapeOrientation() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    // The bar belongs to the library home only: a back-stack pop can land on any page, so re-derive
    // the destination instead of trusting whoever last called setDetailMode().
    private void syncBottomBarToCurrentFragment() {
        bottomBarDestinationHome = getSupportFragmentManager().findFragmentById(R.id.FLFragmentContainer)
                instanceof ShortcutsFragment;
        setBottomNavigationVisible(true);
    }

    public void setBottomNavigationVisible(boolean visible) {
        if (bottomNavigation == null) return;
        boolean show = visible && bottomBarDestinationHome && !isLandscapeOrientation();
        bottomNavigation.setVisibility(show ? View.VISIBLE : View.GONE);
        View backdrop = findViewById(R.id.BottomGlassBackdrop);
        if (backdrop != null) {
            boolean blurTheme = Boolean.TRUE.equals(backdrop.getTag());
            backdrop.setVisibility(show && blurTheme
                    && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && com.zhao.pocketdeck.ui.BlurHelper.isBlurEnabled(this)
                    ? View.VISIBLE : View.GONE);
        }
    }

    public void setMainToolbarVisible(boolean visible) {
        if (mainToolbar == null) return;
        mainToolbar.setVisibility((visible && !isLandscapeOrientation()) ? View.VISIBLE : View.GONE);
    }

    public void navigateToMainDestination(int menuItemId) {
        if (navigationView == null) return;
        MenuItem destination = navigationView.getMenu().findItem(menuItemId);
        if (destination == null) return;
        navigationView.setCheckedItem(menuItemId);
        onNavigationItemSelected(destination);
    }

    private void applyImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersiveMode();
    }

    public void setDetailMode(boolean detail) {
        setBottomNavigationVisible(!detail);
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(detail);
            if (detail) actionBar.setHomeAsUpIndicator(R.drawable.ui_ic_back);
        }
    }

    private void show(Fragment fragment, boolean reverse) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        if (reverse) {
            fragmentManager.beginTransaction().setReorderingAllowed(true)
                    .setCustomAnimations(R.anim.slide_in_down, R.anim.slide_out_up)
                    .replace(R.id.FLFragmentContainer, fragment)
                    .commit();
        } else {
            fragmentManager.beginTransaction().setReorderingAllowed(true)
                    .setCustomAnimations(R.anim.slide_in_up, R.anim.slide_out_down)
                    .replace(R.id.FLFragmentContainer, fragment)
                    .commit();
        }

        drawerLayout.closeDrawer(GravityCompat.START);
    }

    public void showAboutDialog() {
        com.zhao.pocketdeck.ui.AboutComposeDialog.show(this);
    }

    private void setNavigationViewItemTextColor(NavigationView navigationView, int color) {
        for (int i = 0; i < navigationView.getMenu().size(); i++) {
            MenuItem menuItem = navigationView.getMenu().getItem(i);
            setMenuItemTextColor(menuItem, color);

            if (menuItem.hasSubMenu()) {
                for (int j = 0; j < menuItem.getSubMenu().size(); j++) {
                    MenuItem subMenuItem = menuItem.getSubMenu().getItem(j);
                    setMenuItemTextColor(subMenuItem, color);
                }
            }
        }
    }

    private void setMenuItemTextColor(MenuItem menuItem, int color) {
        SpannableString spanString = new SpannableString(menuItem.getTitle());
        spanString.setSpan(new ForegroundColorSpan(color), 0, spanString.length(), 0);
        menuItem.setTitle(spanString);
    }

    @Override
    protected void onDestroy() {
        com.zhao.pocketdeck.ui.controllertest.ControllerTestBus.onActiveChanged = null;
        com.zhao.pocketdeck.ui.controllertest.ControllerTestBus.onIdentify = null;
        super.onDestroy();
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == OPEN_IMAGE_REQUEST_CODE && resultCode == RESULT_OK) {
            Bitmap bitmap = ImageUtils.getBitmapFromUri(this, data.getData(), 1280);
            if (bitmap == null) return;
            File userWallpaperFile = WineThemeManager.getUserWallpaperFile(this);
            ImageUtils.save(bitmap, userWallpaperFile, Bitmap.CompressFormat.PNG, 100);
        }
    }
}
