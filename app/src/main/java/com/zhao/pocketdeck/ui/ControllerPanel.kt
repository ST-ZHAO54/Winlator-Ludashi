package com.zhao.pocketdeck.ui

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.XServerDisplayActivity
import com.zhao.pocketdeck.ui.theme.WinZShapes
import com.zhao.pocketdeck.winhandler.WinHandler
import kotlinx.coroutines.delay
import java.util.Locale

// Unified controller settings, modelled on Bannerlator's in-game Controls tab: one panel with
// segmented sub-tabs (Players / Gyro / Vibration / Buttons) instead of separate dialogs. Every
// change goes through XServerDisplayActivity's ctl* methods, which apply it to WinHandler live and
// save it per game (or per container) exactly like the legacy dialogs.

@Composable
internal fun ControllerPanel(activity: XServerDisplayActivity) {
    val winHandler = activity.winHandler ?: return
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.players),
        stringResource(R.string.gyroscope),
        stringResource(R.string.vibration),
        stringResource(R.string.controller_buttons_tab),
        stringResource(R.string.pad_tab),
    )
    CompactPanelScope {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TabStrip(tabs, tab) { tab = it }
            when (tab) {
                0 -> PlayersTab(activity, winHandler)
                1 -> GyroTab(activity, winHandler)
                2 -> VibrationTab(activity, winHandler)
                3 -> ButtonsTab(activity)
                else -> PadTab(activity)
            }
        }
    }
}

/**
 * The sidebar panel is narrow: a large system font size made every label wrap or get cut. Inside
 * the panel the font scale is capped at 1.0 and the text styles are one step smaller, so the
 * controls keep their shape at any system setting.
 */
@Composable
private fun CompactPanelScope(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val t = MaterialTheme.typography
    val compact = t.copy(
        titleMedium = t.titleSmall,
        bodyLarge = t.bodyMedium,
        bodyMedium = t.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
        bodySmall = t.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
        labelLarge = t.labelMedium.copy(fontSize = 13.sp),
        labelMedium = t.labelMedium.copy(fontSize = 12.sp),
    )
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1f))) {
        MaterialTheme(colorScheme = MaterialTheme.colorScheme, shapes = MaterialTheme.shapes, typography = compact) {
            content()
        }
    }
}

// ---- Players ----

@Composable
private fun PlayersTab(activity: XServerDisplayActivity, winHandler: WinHandler) {
    // Slot occupancy changes with hot-plug; re-read it every second while the tab is visible.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(1000); tick++ }
    }
    val slots = remember(tick) { winHandler.playerSlotAssignments }
    val slotEntries = stringArrayResource(R.array.players_slot_entries).toList()

    if (slots.isEmpty()) Hint(stringResource(R.string.players_none))
    slots.forEach { info ->
        Card {
            val name = if (info.isOnScreen) stringResource(R.string.players_on_screen) else info.displayName
            val now = if (info.currentSlot >= 0) stringResource(R.string.players_now_player, info.currentSlot + 1)
                      else stringResource(R.string.players_now_none)
            val statusLine = when {
                info.isOnScreen || info.batteryPercent < 0 -> now
                info.batteryCharging -> "$now · " + stringResource(R.string.players_battery_charging_pct, info.batteryPercent)
                else -> "$now · " + stringResource(R.string.ui_battery_pct, info.batteryPercent)
            }
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(statusLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Positions: 0 Auto, 1..4 Player 1..4, 5 Ignore.
                val sel = when {
                    info.override == WinHandler.SLOT_IGNORE -> 5
                    info.override >= 0 -> info.override + 1
                    else -> 0
                }
                Box(Modifier.weight(1f)) {
                    Dropdown(slotEntries, sel) { pos ->
                        val desired = when (pos) { 0 -> -1; 5 -> WinHandler.SLOT_IGNORE; else -> pos - 1 }
                        if (desired != info.override) {
                            activity.ctlSetPlayerSlot(info.descriptor, desired)
                            tick++
                        }
                    }
                }
                if (!info.isOnScreen && info.currentSlot >= 0) {
                    OutlinedButton({ winHandler.testRumble(info.currentSlot) }, shape = WinZShapes.Small) {
                        Text(stringResource(R.string.players_identify))
                    }
                }
            }
        }
    }

    Card {
        Label(stringResource(R.string.players_on_screen_mode))
        var mode by remember { mutableIntStateOf(activity.ctlOnScreenControllerMode()) }
        Dropdown(stringArrayResource(R.array.players_on_screen_mode_entries).toList(), mode) {
            mode = it
            activity.ctlSetOnScreenControllerMode(it)
        }
        var autoHide by remember { mutableStateOf(activity.ctlAutoHideControlsOnPad()) }
        SwitchRow(stringResource(R.string.players_auto_hide), autoHide) {
            autoHide = it
            activity.ctlSetAutoHideControlsOnPad(it)
            tick++
        }
        var alwaysOnVirtual by remember { mutableStateOf(activity.ctlAlwaysOnVirtualGamepad()) }
        SwitchRow(stringResource(R.string.players_always_on_virtual), alwaysOnVirtual) {
            alwaysOnVirtual = it
            activity.ctlSetAlwaysOnVirtualGamepad(it)
            tick++
        }
        var autoPauseDisconnect by remember { mutableStateOf(activity.ctlAutoPauseOnPadDisconnect()) }
        SwitchRow(stringResource(R.string.players_auto_pause_disconnect), autoPauseDisconnect) {
            autoPauseDisconnect = it
            activity.ctlSetAutoPauseOnPadDisconnect(it)
        }
        Label(stringResource(R.string.players_disconnect_debounce))
        val debounceValues = listOf(200, 400, 800, 1500)
        var debounceIdx by remember {
            val cur = activity.ctlDisconnectDebounceMs()
            val idx = debounceValues.indices.minByOrNull { kotlin.math.abs(debounceValues[it] - cur) } ?: 1
            mutableIntStateOf(idx)
        }
        Dropdown(stringArrayResource(R.array.players_disconnect_debounce_entries).toList(), debounceIdx) { idx ->
            debounceIdx = idx
            activity.ctlSetDisconnectDebounceMs(debounceValues[idx])
        }
    }
    OutlinedButton({ activity.ctlResetInput(); tick++ }, Modifier.fillMaxWidth(), shape = WinZShapes.Medium) {
        Text(stringResource(R.string.players_reset_input))
    }
    Hint(stringResource(R.string.players_hint))
}

// ---- Gyro ----

@Composable
private fun GyroTab(activity: XServerDisplayActivity, winHandler: WinHandler) {
    if (!activity.ctlHasGyroSensor()) {
        Hint(stringResource(R.string.gyro_not_available))
        return
    }
    var enabled by remember { mutableStateOf(winHandler.isGyroEnabled) }
    var target by remember { mutableIntStateOf(winHandler.gyroTarget) }
    var mode by remember { mutableIntStateOf(winHandler.gyroMode) }
    var activator by remember { mutableIntStateOf(winHandler.gyroActivator) }
    var activationMode by remember { mutableIntStateOf(winHandler.gyroActivationMode) }
    var invertX by remember { mutableStateOf(winHandler.isGyroInvertX) }
    var invertY by remember { mutableStateOf(winHandler.isGyroInvertY) }

    Card {
        SwitchRow(stringResource(R.string.gyro_enable), enabled) {
            enabled = it
            activity.ctlSetGyroEnabled(it)
        }
    }
    Card {
        Label(stringResource(R.string.gyro_target))
        ChipRow(stringArrayResource(R.array.gyro_target_entries).toList(), target) {
            target = it
            activity.ctlSetGyroTarget(it)
            mode = winHandler.gyroMode // the mouse target forces rate mode
        }
        Spacer(Modifier.height(8.dp))
        Label(stringResource(R.string.gyro_mode))
        val modeLocked = target == WinHandler.GYRO_TARGET_MOUSE || !activity.ctlHasRotationSensor()
        ChipRow(stringArrayResource(R.array.gyro_mode_entries).toList(), mode, enabled = !modeLocked) {
            activity.ctlSetGyroMode(it)
            mode = winHandler.gyroMode
        }
    }
    Card {
        Label(stringResource(R.string.gyro_activator))
        Dropdown(stringArrayResource(R.array.gyro_activator_entries).toList(), activator) {
            activator = it
            activity.ctlSetGyroActivator(it)
        }
        Spacer(Modifier.height(8.dp))
        Label(stringResource(R.string.gyro_activation_mode))
        ChipRow(stringArrayResource(R.array.gyro_activation_mode_entries).toList(), activationMode) {
            activationMode = it
            activity.ctlSetGyroActivationMode(it)
        }
    }
    Card {
        SliderRow(stringResource(R.string.gyro_sensitivity), winHandler.gyroSensitivity, 0.1f..10f, 98,
            { String.format(Locale.US, "%.1f", it) },
            { v, persist -> activity.ctlSetGyroSensitivity(v, persist) })
        SliderRow(stringResource(R.string.gyro_deadzone), winHandler.gyroDeadzone, 0f..0.5f, 49,
            { String.format(Locale.US, "%.2f", it) },
            { v, persist -> activity.ctlSetGyroDeadzone(v, persist) })
        SliderRow(stringResource(R.string.gyro_smoothing), winHandler.gyroSmoothing, 0f..0.95f, 18,
            { String.format(Locale.US, "%.2f", it) },
            { v, persist -> activity.ctlSetGyroSmoothing(v, persist) })
        SwitchRow(stringResource(R.string.gyro_invert_x), invertX) { invertX = it; activity.ctlSetGyroInvertX(it) }
        SwitchRow(stringResource(R.string.gyro_invert_y), invertY) { invertY = it; activity.ctlSetGyroInvertY(it) }
    }
    Card {
        var status by remember {
            mutableIntStateOf(if (activity.ctlIsGyroCalibrated()) R.string.gyro_calibrated else R.string.gyro_not_calibrated)
        }
        var busy by remember { mutableStateOf(false) }
        Text(stringResource(status), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                busy = true
                status = R.string.gyro_calibrating
                activity.ctlCalibrateGyro { code ->
                    busy = false
                    status = when (code) {
                        0 -> R.string.gyro_calibrated
                        1 -> R.string.gyro_calibration_moved
                        else -> R.string.gyro_calibration_failed
                    }
                }
            }, Modifier.weight(1f), enabled = !busy && activity.ctlHasRateSensor(), shape = WinZShapes.Small) {
                Text(stringResource(R.string.gyro_calibrate), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton({
                activity.ctlClearGyroCalibration()
                status = R.string.gyro_not_calibrated
            }, Modifier.weight(1f), enabled = !busy, shape = WinZShapes.Small) {
                Text(stringResource(R.string.gyro_clear_calibration), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (mode == WinHandler.GYRO_MODE_ORIENTATION) {
            OutlinedButton({ activity.ctlRecenterGyro() }, Modifier.fillMaxWidth(), shape = WinZShapes.Small) {
                Text(stringResource(R.string.gyro_recenter))
            }
        }
    }
    Hint(stringResource(R.string.gyro_hint))
}

// ---- Vibration ----

@Composable
private fun VibrationTab(activity: XServerDisplayActivity, winHandler: WinHandler) {
    var master by remember { mutableStateOf(winHandler.isVibrationMasterEnabled) }
    var mode by remember { mutableIntStateOf(winHandler.vibrationMode) }
    var motors by remember { mutableIntStateOf(winHandler.rumbleMotors) }

    Card {
        SwitchRow(stringResource(R.string.vibration_master), master) {
            master = it
            activity.ctlSetVibrationMaster(it)
        }
    }
    Card {
        Label(stringResource(R.string.vibration_mode))
        ChipRow(stringArrayResource(R.array.vibration_mode_entries).toList(), mode, enabled = master, perRow = 2) {
            mode = it
            activity.ctlSetVibrationMode(it)
        }
        Spacer(Modifier.height(8.dp))
        Label(stringResource(R.string.vibration_motors))
        ChipRow(stringArrayResource(R.array.vibration_motors_entries).toList(), motors, enabled = master) {
            activity.ctlSetRumbleMotors(it)
            motors = winHandler.rumbleMotors
        }
        Spacer(Modifier.height(4.dp))
        SliderRow(stringResource(R.string.vibration_intensity), winHandler.vibrationIntensity.toFloat(), 0f..100f, 19,
            { "${it.toInt()}%" },
            { v, persist -> activity.ctlSetVibrationIntensity(v.toInt(), persist) }, enabled = master)
    }
    Card {
        Label(stringResource(R.string.vibration_slots))
        for (slot in 0 until winHandler.maxControllers) {
            var on by remember(slot) { mutableStateOf(winHandler.isVibrationEnabledForSlot(slot)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.vibration_slot, slot + 1), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium)
                OutlinedButton({ winHandler.testRumble(slot) }, enabled = master && winHandler.slotHasVibrator(slot),
                    shape = WinZShapes.Small) { Text(stringResource(R.string.vibration_test)) }
                Spacer(Modifier.width(8.dp))
                Switch(on, { on = it; winHandler.setVibrationEnabledForSlot(slot, it) }, enabled = master)
            }
        }
    }
    Hint(stringResource(R.string.vibration_hint))
}

// ---- Buttons ----

private val MENU_BUTTON_CODES = intArrayOf(0, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START,
    KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR)

@Composable
private fun ButtonsTab(activity: XServerDisplayActivity) {
    Card {
        Label(stringResource(R.string.controller_menu_button))
        var sel by remember { mutableIntStateOf(MENU_BUTTON_CODES.indexOf(activity.ctlMenuButtonKeyCode()).coerceAtLeast(0)) }
        Dropdown(stringArrayResource(R.array.controller_menu_button_entries).toList(), sel) {
            sel = it
            activity.ctlSetMenuButtonKeyCode(MENU_BUTTON_CODES[it])
        }
    }
    Card {
        Text(stringResource(R.string.controller_test_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        OutlinedButton({ activity.ctlOpenControllerTest() }, Modifier.fillMaxWidth(), shape = WinZShapes.Small) {
            Text(stringResource(R.string.controller_test))
        }
    }
}

// ---- Pad (BANNERIN transport, ported from Bannerlator) ----

@Composable
private fun PadTab(activity: XServerDisplayActivity) {
    val fromEnv = stringResource(R.string.pad_from_env)

    PadStatusCard()

    Card {
        Label(stringResource(R.string.pad_identity))
        val choices = remember { activity.ctlControllerIdentityChoices() }
        var identity by remember { mutableStateOf(activity.ctlControllerIdentity()) }
        val identityLocked = remember { activity.ctlControllerIdentityFromEnv() }
        val sel = choices.indexOfFirst { it.value == identity }.coerceAtLeast(0)
        if (identityLocked) {
            Text(choices.getOrNull(sel)?.label ?: identity, style = MaterialTheme.typography.bodyMedium)
            Hint(fromEnv)
        } else {
            Dropdown(choices.map { it.label }, sel) { i ->
                activity.ctlSetControllerIdentity(choices[i].value)
                identity = activity.ctlControllerIdentity()
            }
        }
        Hint(stringResource(R.string.pad_identity_hint))
    }

    Card {
        var dinput by remember { mutableStateOf(activity.ctlDInputVibration()) }
        val dinputLocked = remember { activity.ctlDInputVibrationFromEnv() }
        SwitchRow(stringResource(R.string.pad_dinput_vibration), dinput, enabled = !dinputLocked) {
            activity.ctlSetDInputVibration(it)
            dinput = activity.ctlDInputVibration()
        }
        Hint(if (dinputLocked) fromEnv else stringResource(R.string.pad_dinput_vibration_hint))
    }

    Card {
        Label(stringResource(R.string.pad_stick_updates))
        var pacing by remember { mutableStateOf(activity.ctlStickPacing()) }
        val pacingLocked = remember { activity.ctlStickPacingFromEnv() }
        val modeIndex = when (pacing.mode) {
            com.zhao.pocketdeck.core.StickPacing.MODE_FIXED -> 1
            com.zhao.pocketdeck.core.StickPacing.MODE_OFF -> 2
            else -> 0
        }
        ChipRow(stringArrayResource(R.array.pad_stick_mode_entries).toList(), modeIndex, enabled = !pacingLocked) { i ->
            val next = when (i) {
                1 -> com.zhao.pocketdeck.core.StickPacing(com.zhao.pocketdeck.core.StickPacing.MODE_FIXED,
                    com.zhao.pocketdeck.core.StickPacing.FIXED_DEFAULT)
                2 -> com.zhao.pocketdeck.core.StickPacing(com.zhao.pocketdeck.core.StickPacing.MODE_OFF, 0)
                else -> com.zhao.pocketdeck.core.StickPacing.DEFAULT
            }
            activity.ctlSetStickPacing(next)
            pacing = activity.ctlStickPacing()
        }
        if (pacing.mode != com.zhao.pocketdeck.core.StickPacing.MODE_OFF) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    activity.ctlSetStickPacing(pacing.step(-1)); pacing = activity.ctlStickPacing()
                }, enabled = !pacingLocked, shape = WinZShapes.Small) { Text("\u2212") }
                Text(
                    if (pacing.mode == com.zhao.pocketdeck.core.StickPacing.MODE_FIXED)
                        stringResource(R.string.pad_stick_rate_fixed, pacing.hz)
                    else stringResource(R.string.pad_stick_rate_auto, pacing.hz),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton({
                    activity.ctlSetStickPacing(pacing.step(1)); pacing = activity.ctlStickPacing()
                }, enabled = !pacingLocked, shape = WinZShapes.Small) { Text("+") }
            }
        }
        Hint(if (pacingLocked) fromEnv else stringResource(R.string.pad_stick_updates_hint))
    }

    Card {
        val available = remember { activity.ctlDirectXInputAvailable() }
        var direct by remember { mutableStateOf(activity.ctlDirectXInput()) }
        SwitchRow(stringResource(R.string.pad_direct_xinput), direct, enabled = available) {
            activity.ctlSetDirectXInput(it)
            direct = activity.ctlDirectXInput()
        }
        if (!available) {
            Hint(stringResource(R.string.pad_direct_xinput_missing))
        } else {
            Hint(stringResource(if (activity.ctlDirectXInputActive()) R.string.pad_direct_xinput_active
                                else R.string.pad_direct_xinput_inactive))
            Hint(stringResource(R.string.pad_direct_xinput_hint))
        }
    }
}

/**
 * What the BANNERIN transport is doing right now, refreshed every second: whether the native
 * writer loaded, and per player slot how many states the app sent, how many times a game process
 * opened the pad and how many input events those readers got. "Game reads 0" while a pad is
 * pressed means the game side never attached.
 */
@Composable
private fun PadStatusCard() {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }
    Card {
        Label(stringResource(R.string.pad_status))
        // Reading the ticker here recomposes the card, and re-reads the counters, every second.
        val rows = if (tick >= 0) padStatusRows() else emptyList()
        if (!com.zhao.pocketdeck.inputcontrols.BannerinWriter.isNativeLoaded()) {
            Text(stringResource(R.string.pad_status_no_native), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error)
        } else if (rows.isEmpty()) {
            Text(stringResource(R.string.pad_status_no_slots), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error)
        } else {
            rows.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("P${r[0]}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        color = if (r[2] > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.pad_status_slot, r[1], r[2], r[3]),
                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Per prepared slot: player number, states sent, game opens, events read. */
private fun padStatusRows(): List<LongArray> {
    if (!com.zhao.pocketdeck.inputcontrols.BannerinWriter.isNativeLoaded()) return emptyList()
    val out = ArrayList<LongArray>()
    for (slot in 0 until 4) {
        fun stat(which: Int) = com.zhao.pocketdeck.inputcontrols.BannerinWriter.getSlotStat(slot, which)
        if (stat(com.zhao.pocketdeck.inputcontrols.BannerinWriter.STAT_HAS_BACKING) == 0L) continue
        out.add(longArrayOf(
            (slot + 1).toLong(),
            stat(com.zhao.pocketdeck.inputcontrols.BannerinWriter.STAT_PUBLISHES),
            stat(com.zhao.pocketdeck.inputcontrols.BannerinWriter.STAT_READER_ATTACHES),
            stat(com.zhao.pocketdeck.inputcontrols.BannerinWriter.STAT_READER_EVENTS),
        ))
    }
    return out
}

// ---- Building blocks ----

/**
 * The sub-tabs: one row of compact pills, each sized to its whole label on one line. When they do
 * not all fit the panel (large system font, narrow sidebar) the row scrolls sideways instead of
 * squeezing or breaking the labels.
 */
@Composable
private fun TabStrip(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState()
    // Keep the selected tab fully visible, with its left neighbour peeking in when there is one.
    LaunchedEffect(selected) { state.animateScrollToItem((selected - 1).coerceAtLeast(0)) }
    LazyRow(
        Modifier.fillMaxWidth(),
        state = state,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(labels) { i, label ->
            val on = selected == i
            Surface(
                onClick = { if (!on) onSelect(i) },
                shape = WinZShapes.Small,
                color = if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                contentColor = if (on) MaterialTheme.colorScheme.onSecondaryContainer
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                border = if (on) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    label,
                    Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(shape = WinZShapes.Medium, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            content()
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked, onChange, enabled = enabled)
    }
}

/** Equal-width selectable chips, wrapped into rows of [perRow] (Bannerlator's ModeChipGrid). */
@Composable
private fun ChipRow(options: List<String>, selected: Int, enabled: Boolean = true, perRow: Int = 3, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.indices.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { i ->
                    FilterChip(
                        selected = selected == i,
                        onClick = { if (selected != i) onSelect(i) },
                        enabled = enabled,
                        label = {
                            Text(options[i], Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Dropdown(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton({ expanded = true }, Modifier.fillMaxWidth(), shape = WinZShapes.Small) {
            Text(options.getOrElse(selected) { options.firstOrNull().orEmpty() }, Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Outlined.KeyboardArrowDown, null)
        }
        DropdownMenu(expanded, { expanded = false }) {
            options.forEachIndexed { i, text ->
                DropdownMenuItem(text = { Text(text) }, onClick = {
                    expanded = false
                    if (i != selected) onSelect(i)
                })
            }
        }
    }
}

/** A slider applied live while dragging and saved once on release. */
@Composable
private fun SliderRow(
    label: String,
    initial: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: (Float) -> String,
    onChange: (Float, Boolean) -> Unit,
    enabled: Boolean = true,
) {
    var value by remember { mutableFloatStateOf(initial.coerceIn(range)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(format(value), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
    Slider(value, { value = it; onChange(it, false) }, enabled = enabled, valueRange = range, steps = steps,
        onValueChangeFinished = { onChange(value, true) })
}
