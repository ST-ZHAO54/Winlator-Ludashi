package com.zhao.pocketdeck.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.XServerDisplayActivity
import com.zhao.pocketdeck.core.PocketDeckPowerOptimizer
import com.zhao.pocketdeck.ui.handheld.HandheldGlass
import com.zhao.pocketdeck.ui.handheld.HandheldVisualConfig
import com.zhao.pocketdeck.ui.handheld.accentGlassSurface
import com.zhao.pocketdeck.ui.handheld.glassSurface
import com.zhao.pocketdeck.ui.theme.*
import com.zhao.pocketdeck.widget.SeekBar as LegacySlider
import java.util.Locale

// WinLite's unified rail/panel presentation, adapted to Ludashi's existing rendering,
// HUD and input bindings. The native binding tree stays attached but hidden, so backend
// listeners and their autosave/renderer-specific visibility remain authoritative.
// Runtime diagnostics use a bounded background probe; renderer bindings stay authoritative.
class ModernSidebarController internal constructor(internal val activity: XServerDisplayActivity, private val root: ViewGroup) {
    internal var selected by mutableIntStateOf(R.id.LLSubFPS)
    internal var revision by mutableIntStateOf(0)
    internal var paused by mutableStateOf(false)
    internal var opened by mutableStateOf(false)
    internal val panelRoots = listOf(R.id.LLSubGraphics, R.id.LLSubScreen, R.id.LLSubInput, R.id.LLSubFPS, R.id.LLSubTaskManager)
        .associateWith { activity.findViewById<View>(it) }
    // Coalesce control updates into one UI snapshot after the legacy widgets
    // have applied their dependent visibility/selection changes.
    private var refreshPosted = false
    internal fun refresh() {
        if (refreshPosted) return
        refreshPosted = true
        root.post {
            refreshPosted = false
            revision++
        }
    }
    internal fun select(panel: Int) {
        selected = panel
        val button = when (panel) {
            R.id.LLSubGraphics -> R.id.BTItemGraphics
            R.id.LLSubScreen -> R.id.BTItemScreen
            R.id.LLSubInput -> R.id.BTItemInput
            R.id.LLSubTaskManager -> R.id.BTItemTaskManager
            else -> R.id.BTItemFPS
        }
        activity.findViewById<View>(button)?.performClick()
        if (opened && panel == R.id.LLSubGraphics) activity.requestSidebarRuntimeStatus()
        else activity.cancelSidebarRuntimeStatus()
        refresh()
    }
    fun onRuntimeStatusChanged() { revision++ }
    fun onLocaleChanged() { revision++ }
    fun onClosed() { opened = false; activity.cancelSidebarRuntimeStatus() }
    fun onOpened(isPaused: Boolean) { opened = true; paused = isPaused; select(selected) }
    internal fun pause() { activity.findViewById<View>(R.id.BTItemPause)?.performClick(); paused = !paused }
    internal fun exit() { activity.findViewById<View>(R.id.BTItemExit)?.performClick() }
}

object ModernSidebarHost {
    @JvmStatic fun attach(activity: XServerDisplayActivity): ModernSidebarController? {
        val root = activity.findViewById<ViewGroup>(R.id.IngameSidebarRoot) ?: return null
        val controller = ModernSidebarController(activity, root)
        // Hide the complete old presentation, rather than toggling individual descendants.
        // All its IDs/listeners remain available to the Activity and binding helpers.
        for (i in 0 until root.childCount) root.getChildAt(i).visibility = View.GONE
        val host = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { WinZOverlayTheme { Sidebar(controller) } }
        }
        root.addView(host, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return controller
    }
}

private data class Section(val id: Int, val icon: Int, val label: Int)
/** Rail id of the unified controller panel (Players / Gyro / Vibration / Buttons). */
private const val CONTROLLER_PANEL = -320
/** Rail id of the merged PocketDeck quick-controls panel (metrics / brightness / volume / power modes / sync / screenshot). */
private const val QUICK_PANEL = -330
private val sections = listOf(
    Section(R.id.LLSubGraphics, R.drawable.ic_sidebar_gpu, R.string.ui_rendering),
    Section(R.id.LLSubScreen, R.drawable.ic_sidebar_effects, R.string.ui_screen),
    Section(R.id.LLSubInput, R.drawable.icon_mouse, R.string.ui_input),
    Section(R.id.LLSubFPS, R.drawable.ic_sidebar_performance, R.string.ui_hud),
    Section(R.id.LLSubTaskManager, R.drawable.ic_sidebar_task_manager, R.string.ui_task_manager)
)

@Composable
private fun Sidebar(state: ModernSidebarController) {
    val prefs = remember(state.activity) {
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(state.activity)
    }
    val glassOpacity = remember(state.revision) {
        prefs.getFloat(com.zhao.pocketdeck.ui.handheld.HandheldVisualConfig.PREF_GLASS_OPACITY, 0.56f)
            .coerceIn(0.35f, 0.85f)
            .let { (it + 0.18f).coerceAtMost(0.90f) }
    }
    val accentPreset = remember(state.revision) {
        prefs.getString(
            com.zhao.pocketdeck.ui.handheld.HandheldVisualConfig.PREF_ACCENT,
            com.zhao.pocketdeck.ui.handheld.HandheldVisualConfig.ACCENT_AUTO
        ) ?: com.zhao.pocketdeck.ui.handheld.HandheldVisualConfig.ACCENT_AUTO
    }
    val accent = remember(accentPreset) {
        com.zhao.pocketdeck.ui.handheld.HandheldVisualConfig.resolveAccent(accentPreset, Color(0xFF66B2FF))
    }

    Box(
        Modifier
            .fillMaxSize()
            .padding(start = 6.dp, top = 10.dp, end = 10.dp, bottom = 10.dp)
            .pointerInput(Unit) { }
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xF0141824))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(22.dp))
    ) {
        Row(Modifier.fillMaxSize()) {
            // Left matte vertical icon rail
            BoxWithConstraints(
                Modifier
                    .width(60.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF10131D))
            ) {
            val cellSize = minOf(44.dp, (maxHeight - 48.dp) / 9).coerceAtLeast(34.dp)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Quick Controls
                RailButton(state.selected == QUICK_PANEL, { state.selected = QUICK_PANEL }, cellSize, accent) {
                    Icon(Icons.Outlined.Tune, "快捷控制", Modifier.size(21.dp))
                }
                // Controller
                RailButton(state.selected == CONTROLLER_PANEL, { state.selected = CONTROLLER_PANEL }, cellSize, accent) {
                    Icon(Icons.Outlined.SportsEsports, stringResource(R.string.controller_settings), Modifier.size(22.dp))
                }
                sections.forEach { section ->
                    RailButton(state.selected == section.id, { state.select(section.id) }, cellSize, accent) {
                        Icon(painterResource(section.icon), stringResource(section.label), Modifier.size(21.dp))
                    }
                }
                if (com.zhao.pocketdeck.steam.SteamSocial.enabled(state.activity)) RailButton(state.selected == -310, { state.selected = -310 }, cellSize, accent) {
                    Icon(Icons.Outlined.People, stringResource(R.string.steam_friends))
                }
                Spacer(Modifier.weight(1f))
                HorizontalDivider(Modifier.padding(vertical = 2.dp, horizontal = 4.dp), color = Color.White.copy(alpha = 0.10f))
                RailButton(false, state::pause, cellSize, accent) {
                    Icon(if (state.paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, stringResource(if (state.paused) R.string.ui_resume else R.string.ui_pause), Modifier.size(21.dp))
                }
                RailButton(false, state::exit, cellSize, accent) { Icon(Icons.Outlined.PowerSettingsNew, stringResource(R.string.ui_exit), Modifier.size(21.dp), tint = Color(0xFFFF7A7A)) }
            }
            }
            VerticalDivider(color = Color.White.copy(alpha = 0.08f))
            // Compose only the selected panel.
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val panel = state.selected
                val section = sections.firstOrNull { it.id == panel } ?: sections[3]
                val source = state.panelRoots[panel]
                Column(
                    Modifier.fillMaxSize()
                        .then(if (panel == R.id.LLSubTaskManager || panel == -310) Modifier
                              else Modifier.verticalScroll(rememberScrollState()))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val revision = state.revision
                    if (panel == QUICK_PANEL) {
                        val clockText = remember(state.opened, state.revision) {
                            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                        }
                        val topBatt = remember(state.opened, state.revision) {
                            runCatching {
                                val batt = state.activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                                val lvl = batt?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                                val scale = batt?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                                if (lvl >= 0 && scale > 0) Math.round(lvl * 100f / scale) else -1
                            }.getOrDefault(-1)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accent.copy(alpha = 0.18f))
                                    .padding(horizontal = 9.dp, vertical = 2.dp)
                            ) {
                                Text("POCKETDECK", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("快捷控制",
                                    Modifier.weight(1f),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (topBatt >= 0) "$clockText  ·  $topBatt%" else clockText,
                                    color = Color.White.copy(alpha = 0.65f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        if (state.opened) QuickControlsPanel(state, accent)
                    } else if (panel == CONTROLLER_PANEL) {
                        Text(stringResource(R.string.controller_settings),
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                        if (state.opened) ControllerPanel(state.activity)
                    } else if (panel == -310) { if (state.opened) com.zhao.pocketdeck.steam.SteamFriendsScreen() } else if (panel == R.id.LLSubTaskManager && source != null) {
                        TaskManagerPanel(source, true)
                    } else {
                        Text(stringResource(section.label),
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                        if (panel == R.id.LLSubGraphics)
                            RuntimeStatusCard(state.activity.sidebarRuntimeStatusRows)
                        if (panel == R.id.LLSubScreen) FullscreenModeSelector(state)
                        if (source is ViewGroup)
                            LegacyFields(source, revision, true, state::refresh,
                                stringResource(section.label),
                                if (panel == R.id.LLSubInput) state else null)
                    }
                }
            }
        }
    }
}

@Composable
private fun RailButton(
    selected: Boolean,
    click: () -> Unit,
    cellSize: androidx.compose.ui.unit.Dp,
    accent: Color,
    icon: @Composable () -> Unit
) {
    val fill by animateColorAsState(
        if (selected) accent else Color.Transparent,
        WinZMotion.standard(150),
        label = "railSelection"
    )
    Surface(
        click,
        Modifier.size(cellSize),
        shape = RoundedCornerShape(13.dp),
        color = fill,
        contentColor = if (selected) Color(0xFF0A0E16) else Color.White.copy(alpha = 0.72f)
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

@Composable
internal fun TaskManagerPanel(view: View, active: Boolean) {
    NativeBlock(view, active, Modifier.fillMaxSize())
}

@Composable
private fun NativeBlock(view: View, active: Boolean, modifier: Modifier = Modifier.fillMaxWidth()) {
    AndroidView(factory = {
        (view.parent as? ViewGroup)?.let { parent ->
            val index = parent.indexOfChild(view)
            val marker = View(view.context).apply { tag = view }
            parent.removeView(view)
            parent.addView(marker, index, ViewGroup.LayoutParams(0, 0))
        }
        view.visibility = View.VISIBLE
        view
    }, update = {
        it.importantForAccessibility = if (active) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        (it as? ViewGroup)?.descendantFocusability = if (active) ViewGroup.FOCUS_AFTER_DESCENDANTS else ViewGroup.FOCUS_BLOCK_DESCENDANTS
        if (!active) it.clearFocus()
    }, modifier = modifier)
}

private fun labelOf(view: View): String {
    if (view is TextView && view.text.isNotBlank()) return view.text.toString()
    if (view is ViewGroup) for (i in 0 until view.childCount) {
        val text = labelOf(view.getChildAt(i))
        if (text.isNotBlank()) return text
    }
    return view.contentDescription?.toString().orEmpty()
}

@Composable
private fun LegacyFields(group: ViewGroup, revision: Int, active: Boolean, refresh: () -> Unit, heading: String,
                         sidebar: ModernSidebarController? = null) {
    // Accessing revision re-reads the existing bindings after an action, without reinitializing
    // the controls or triggering their listeners during composition.
    @Suppress("UNUSED_VARIABLE") val snapshot = revision
    for (i in 0 until group.childCount) {
        val view = group.getChildAt(i)
        if (view.visibility != View.VISIBLE) continue
        if (view is TextView && view.id == View.NO_ID &&
            listOf(heading, uiStr(R.string.ui_rendering), uiStr(R.string.ui_display_and_effects), uiStr(R.string.sidebar_controls), "HUD")
                .any { view.text.toString().trim().equals(it, ignoreCase = true) }) continue
        if (view.id == R.id.BTItemToggleFullscreen || view.id == R.id.BTItemSoftStretch) continue
        // These open the legacy dialogs; the modern sidebar has the unified controller panel instead.
        if (view.id == R.id.BTSubVibration || view.id == R.id.BTSubGyro || view.id == R.id.BTSubPlayers) continue
        // Both fullscreen actions are represented by the display-mode selector.
        when {
            view.tag == "winz-hud-options-v2" && view is ViewGroup -> HudCheckboxGrid(view, revision, refresh)
            view.tag is FpsLimiterControl -> NativeBlock(view.tag as View, active)
            view is FpsLimiterControl -> NativeBlock(view, active)
            view is CompoundButton -> {
                Surface(shape = WinZShapes.Medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(view.text.toString(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(view.isChecked, { view.isChecked = it; refresh() }, enabled = view.isEnabled)
                    }
                }
            }
            view is Spinner -> {
                val adapter = view.adapter
                if (adapter != null && adapter.count > 0) {
                    var expanded by remember(view) { mutableStateOf(false) }
                    val options = (0 until adapter.count).map { adapter.getItem(it).toString() }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton({ expanded = true }, Modifier.fillMaxWidth(), shape = WinZShapes.Small, enabled = view.isEnabled) {
                                Text(options.getOrElse(view.selectedItemPosition) { options.first() }, Modifier.weight(1f))
                                Icon(Icons.Outlined.KeyboardArrowDown, null)
                            }
                            DropdownMenu(expanded, { expanded = false }) {
                                options.forEachIndexed { index, text ->
                                    DropdownMenuItem(text = { Text(text) }, onClick = {
                                        expanded = false
                                        if (index != view.selectedItemPosition) {
                                            view.setSelection(index, false)
                                            // A hidden Spinner never lays itself out, so dispatch its real binding
                                            // explicitly. The binding remains responsible for saving and applying.
                                            view.onItemSelectedListener?.onItemSelected(view, null, index, adapter.getItemId(index))
                                            refresh()
                                        }
                                    })
                                }
                            }
                        }
                        if (view.id == R.id.SPInputControlsProfile) {
                            val edit = sidebar?.activity?.findViewById<View>(R.id.BTInputControlsSettings)
                            IconButton(enabled = edit?.isEnabled == true, onClick = { edit?.performClick(); refresh() }) {
                                Icon(Icons.Outlined.Settings, uiStr(R.string.controls_editor))
                            }
                        }
                    }
                }
            }
            view is LegacySlider -> {
                var value by remember(view, revision) { mutableFloatStateOf(view.value) }
                Slider(value.coerceIn(view.minValue, view.maxValue), {
                    value = it; view.value = it
                    view.onValueChangeListener?.onValueChangeListener(view, view.value, false)
                }, onValueChangeFinished = {
                    view.onValueChangeListener?.onValueChangeListener(view, view.value, true); refresh()
                }, valueRange = view.minValue..view.maxValue, enabled = view.isEnabled)
            }
            view is android.widget.SeekBar -> {
                var value by remember(view, revision) { mutableFloatStateOf(view.progress.toFloat()) }
                Slider(value, { value = it; view.progress = it.toInt() }, onValueChangeFinished = refresh,
                    valueRange = 0f..view.max.toFloat().coerceAtLeast(1f), enabled = view.isEnabled)
            }
            view.hasOnClickListeners() -> {
                val label = labelOf(view)
                if (label.isNotBlank()) OutlinedButton({ view.performClick(); refresh() }, Modifier.fillMaxWidth(), shape = WinZShapes.Medium, enabled = view.isEnabled) { Text(label) }
            }
            view is TextView -> if (view.text.isNotBlank()) Text(view.text.toString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            view is ViewGroup -> LegacyFields(view, revision, active, refresh, heading, sidebar)
        }
    }
}

// Keep all display modes in one selector.
@Composable
private fun FullscreenModeSelector(state: ModernSidebarController) {
    val mode = remember(state.revision) { state.activity.sidebarDisplayMode }
    val entries = listOf(
        0 to uiStr(R.string.sidebar_fit),
        1 to uiStr(R.string.sidebar_stretch),
        2 to uiStr(R.string.sidebar_soft_stretch),
        3 to uiStr(R.string.sidebar_integer_scaling)
    )
    Surface(shape = WinZShapes.Medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(uiStr(R.string.ui_display_mode), style = MaterialTheme.typography.labelLarge)
            entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { (selectedMode, label) ->
                        FilterChip(
                            selected = mode == selectedMode,
                            onClick = { state.activity.setSidebarDisplayMode(selectedMode); state.refresh() },
                            enabled = selectedMode < 2 || state.activity.isSidebarSoftStretchSupported,
                            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuntimeStatusCard(rows: Array<out Array<out String>>) {
    Surface(shape = WinZShapes.Medium, color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, hairlineColor())) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(uiStr(R.string.ui_runtime_status), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row[0], Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(row[1], Modifier.weight(1.6f), style = MaterialTheme.typography.bodySmall,
                        color = when (row[2]) {
                            "active" -> Color(0xFF81C995)
                            "warning" -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        })
                }
            }
        }
    }
}

/** Compact metric grid: the full cell is the tap target, not an oversized checkbox. */
@Composable
private fun HudCheckboxGrid(group: ViewGroup, revision: Int, refresh: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val snapshot = revision
    Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            for (i in 0 until group.childCount) {
                val row = group.getChildAt(i)
                if (row is android.widget.Switch) {
                    HorizontalDivider(Modifier.padding(top = 4.dp, bottom = 6.dp), color = dividerColor())
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        .toggleable(row.isChecked, role = Role.Switch, onValueChange = {
                            row.isChecked = it; refresh()
                        }), verticalAlignment = Alignment.CenterVertically) {
                        Text(row.text.toString(), Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        // Scale only the track; the enclosing row remains an easy tap target.
                        Box(Modifier.width(42.dp), contentAlignment = Alignment.Center) {
                            Switch(row.isChecked, null, Modifier.graphicsLayer { scaleX = .75f; scaleY = .75f })
                        }
                    }
                } else {
                    val fields = if (row is ViewGroup)
                        (0 until row.childCount).map { row.getChildAt(it) }
                    else listOf(row)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fields.filterIsInstance<android.widget.CheckBox>().forEach { field ->
                            HudMetricCell(field, field.isChecked, Modifier.weight(1f), refresh)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMetricCell(field: android.widget.CheckBox, checked: Boolean, modifier: Modifier, refresh: () -> Unit) {
    Row(modifier.heightIn(min = 44.dp)
        .toggleable(checked, enabled = field.isEnabled, role = Role.Checkbox,
            onValueChange = { field.isChecked = it; refresh() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Checkbox(checked, null, Modifier.size(20.dp), enabled = field.isEnabled,
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.onSurface,
                checkmarkColor = MaterialTheme.colorScheme.surface,
                uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant))
        Text(field.text.toString(), Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
            softWrap = field.text.contains(' '), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickControlsPanel(state: ModernSidebarController, accent: Color) {
    val activity = state.activity
    val audioManager = remember(activity) {
        activity.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVol = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var brightness by remember(state.opened, state.revision) {
        val cur = activity.window.attributes.screenBrightness
        mutableFloatStateOf(if (cur >= 0f) cur.coerceIn(0.05f, 1f) else 0.70f)
    }
    var volume by remember(state.opened, state.revision) {
        val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVol / 2)
        mutableFloatStateOf(cur.toFloat().coerceIn(0f, maxVol.toFloat()))
    }
    var fpsLimit by remember(state.opened, state.revision) {
        mutableIntStateOf(activity.sidebarCurrentFpsLimit)
    }
    var thermalOn by remember(state.opened, state.revision) {
        mutableStateOf(activity.isSidebarThermalEnabled)
    }
    var syncMode by remember(state.opened, state.revision) {
        mutableStateOf(activity.sidebarWineSyncMode)
    }
    var dynamicRefresh by remember(state.opened, state.revision) {
        mutableStateOf(activity.isSidebarDynamicRefreshEnabled)
    }
    val summary = remember(state.opened, state.revision) { activity.sidebarHudSummary }
    val batteryPct = remember(state.opened, state.revision) {
        runCatching {
            val batt = activity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = batt?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batt?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (lvl >= 0 && scale > 0) Math.round(lvl * 100f / scale) else -1
        }.getOrDefault(-1)
    }
    val syncStatus = remember(state.opened) { PocketDeckPowerOptimizer.getSyncStatusLabel() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 4 rounded stat tiles
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            QuickStatTile("FPS", if (summary != null && summary[0] > 0f) String.format(Locale.US, "%.0f", summary[0]) else "—", Modifier.weight(1f))
            QuickStatTile("功耗", if (summary != null && summary[1] > 0f) String.format(Locale.US, "%.1fW", summary[1]) else "—", Modifier.weight(1f))
            QuickStatTile("温度", if (summary != null && summary[2] > 0f) String.format(Locale.US, "%.0f°", summary[2]) else "—", Modifier.weight(1f))
            QuickStatTile("电量", if (batteryPct >= 0) "$batteryPct%" else "—", Modifier.weight(1f))
        }

        // Brightness & Volume in one clean matte card
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1A1F2E))
                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Brightness6, null, Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.85f))
                Slider(
                    value = brightness,
                    onValueChange = { v ->
                        brightness = v
                        val lp = activity.window.attributes
                        lp.screenBrightness = v.coerceIn(0.05f, 1f)
                        activity.window.attributes = lp
                    },
                    valueRange = 0.05f..1f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    )
                )
                QuickPercentPill("${(brightness * 100f).toInt()}%")
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.VolumeUp, null, Modifier.size(18.dp), tint = Color.White.copy(alpha = 0.85f))
                Slider(
                    value = volume,
                    onValueChange = { v ->
                        volume = v
                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, v.toInt().coerceIn(0, maxVol), 0)
                    },
                    valueRange = 0f..maxVol.toFloat(),
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    )
                )
                QuickPercentPill("${((volume / maxVol) * 100f).toInt()}%")
            }
        }

        // Power Mode segmented card
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1A1F2E))
                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("能耗模式", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.62f), letterSpacing = 0.5.sp)
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF121622))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple("续航", 30, true),
                    Triple("均衡", 45, true),
                    Triple("性能", 0, false)
                ).forEach { (label, limit, thermal) ->
                    val active = fpsLimit == limit && thermalOn == thermal
                    Box(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) accent else Color.Transparent)
                            .clickable {
                                fpsLimit = limit
                                thermalOn = thermal
                                activity.applySidebarPowerMode(limit, thermal)
                                state.refresh()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (active) Color(0xFF0A0E16) else Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }

        // Wine Sync segmented card
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1A1F2E))
                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Wine 同步后端", Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.62f), letterSpacing = 0.5.sp)
                Text(syncStatus, fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold)
            }
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF121622))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("auto" to "自动", "esync" to "esync", "fsync" to "fsync", "ntsync" to "ntsync").forEach { (id, label) ->
                    val active = syncMode == id
                    Box(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) accent else Color.Transparent)
                            .clickable {
                                syncMode = id
                                activity.setSidebarWineSyncMode(id)
                                Toast.makeText(activity, "已保存 $label，下次重启游戏生效", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (active) Color(0xFF0A0E16) else Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }

        // Dynamic refresh toggle card
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1A1F2E))
                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                .clickable {
                    val next = !dynamicRefresh
                    dynamicRefresh = next
                    activity.setSidebarDynamicRefreshEnabled(next)
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("动态刷新率匹配", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text("默认关闭；按目标帧率切 60/90Hz", fontSize = 10.sp, color = Color.White.copy(alpha = 0.56f))
            }
            Switch(
                checked = dynamicRefresh,
                onCheckedChange = {
                    dynamicRefresh = it
                    activity.setSidebarDynamicRefreshEnabled(it)
                },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0A0E16), checkedTrackColor = accent)
            )
        }

        // 3 icon + label action tiles (Option 2 signature row)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickActionTile(Icons.Outlined.PhotoCamera, "截屏", Modifier.weight(1f)) {
                activity.takeSidebarScreenshot()
            }
            QuickActionTile(Icons.Outlined.Keyboard, "键盘", Modifier.weight(1f)) {
                activity.showSidebarKeyboard()
            }
            QuickActionTile(Icons.Outlined.RestartAlt, "重置手柄", Modifier.weight(1f)) {
                activity.resetSidebarControllers()
                Toast.makeText(activity, "已重置手柄输入状态", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
private fun QuickPercentPill(text: String) {
    Box(
        Modifier
            .width(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF252B3D))
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A1F2E))
            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, label, Modifier.size(20.dp), tint = Color.White.copy(alpha = 0.90f))
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun QuickStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A1F2E))
            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Color.White.copy(alpha = 0.56f), fontSize = 10.sp)
    }
}
