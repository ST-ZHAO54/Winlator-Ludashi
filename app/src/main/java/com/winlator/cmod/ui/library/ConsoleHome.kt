package com.winlator.cmod.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.winlator.cmod.MainActivity
import com.winlator.cmod.R
import com.winlator.cmod.ui.uiStr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/**
 * Main-library home styles. CONSOLE is the controller-first dashboard (the default);
 * STANDARD is the touch library (list or cover grid).
 */
enum class HomeStyle {
    CONSOLE, STANDARD;

    companion object {
        private const val KEY = "home-style"
        @JvmStatic
        fun load(context: Context): HomeStyle =
            runCatching { valueOf(prefs(context).getString(KEY, CONSOLE.name)!!) }.getOrDefault(CONSOLE)
        fun save(context: Context, style: HomeStyle) {
            prefs(context).edit().putString(KEY, style.name).apply()
        }
        private fun prefs(context: Context) =
            context.getSharedPreferences("library_compose_state", Context.MODE_PRIVATE)
    }
}

internal fun homeStyleLabel(style: HomeStyle): String = when (style) {
    HomeStyle.CONSOLE -> uiStr(R.string.home_style_console)
    HomeStyle.STANDARD -> uiStr(R.string.home_style_standard)
}

/**
 * Bridge for analog sticks: MainActivity turns gamepad stick motion into discrete moves while the
 * console home is showing (D-pad and buttons arrive as key events and are handled in Compose).
 */
object ConsoleNav {
    @JvmField @Volatile var active = false
    @JvmField var listener: Listener? = null
    fun interface Listener { fun onMove(dx: Int, dy: Int) }
}

private enum class Pad { LEFT, RIGHT, UP, DOWN, A, B, X, Y, L1, R1, START }
private enum class Zone { NAV, CONTENT }
private enum class DashboardScreen { HOME, QUICK }

private fun padKey(code: Int): Pad? = when (code) {
    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> Pad.LEFT
    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> Pad.RIGHT
    AndroidKeyEvent.KEYCODE_DPAD_UP -> Pad.UP
    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> Pad.DOWN
    AndroidKeyEvent.KEYCODE_BUTTON_A, AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER,
    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> Pad.A
    AndroidKeyEvent.KEYCODE_BUTTON_B, AndroidKeyEvent.KEYCODE_ESCAPE -> Pad.B
    AndroidKeyEvent.KEYCODE_BUTTON_X -> Pad.X
    AndroidKeyEvent.KEYCODE_BUTTON_Y -> Pad.Y
    AndroidKeyEvent.KEYCODE_BUTTON_L1, AndroidKeyEvent.KEYCODE_PAGE_UP -> Pad.L1
    AndroidKeyEvent.KEYCODE_BUTTON_R1, AndroidKeyEvent.KEYCODE_PAGE_DOWN -> Pad.R1
    AndroidKeyEvent.KEYCODE_BUTTON_START, AndroidKeyEvent.KEYCODE_MENU, AndroidKeyEvent.KEYCODE_BUTTON_SELECT -> Pad.START
    else -> null
}

private data class NavEntry(val icon: ImageVector, val label: () -> String)
private data class MenuEntry(val label: String, val run: () -> Unit)

private val BG = Color(0xFF101722)
private val BG_SIDE = Color(0xFF131C2B)
private val BG_CARD = Color(0xFF192638)
private val ACCENT = Color(0xFF1687F8)
private val FOCUS = Color(0xFF299AFF)
private val TEXT_DIM = Color(0xFFAAB6C5)
private val DIVIDER = Color(0xFF344154)

private fun navEntries(): List<NavEntry> = listOf(
    NavEntry(Icons.Outlined.Home) { uiStr(R.string.ui_home) },
    NavEntry(Icons.Outlined.SportsEsports) { uiStr(R.string.library) },
    NavEntry(Icons.Outlined.FolderOpen) { uiStr(R.string.containers) },
    NavEntry(Icons.Outlined.Tune) { uiStr(R.string.console_graphics) },
    NavEntry(Icons.Outlined.Gamepad) { uiStr(R.string.input_controls) },
    NavEntry(Icons.Outlined.Settings) { uiStr(R.string.quick_settings) },
    NavEntry(Icons.Outlined.Info) { uiStr(R.string.about) },
)
private const val NAV_HOME = 0
private const val NAV_LIBRARY = 1
private const val NAV_CONTAINERS = 2
private const val NAV_GRAPHICS = 3
private const val NAV_INPUT = 4
private const val NAV_QUICK = 5
private const val NAV_ABOUT = 6

/**
 * Xbox-style console dashboard: a left navigation column, the selected game's artwork as a large
 * hero, the recent-games shelf and two shortcut cards. The controller moves through it all.
 */
@Composable
internal fun ConsoleHome(
    items: List<LibraryItem>,
    callbacks: LibraryCallbacks,
    showAddGames: MutableState<Boolean>,
    onSwitchStyle: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    DisposableEffect(activity) {
        activity?.setBottomNavigationVisible(false)
        activity?.setMainToolbarVisible(false)
        ConsoleNav.active = true
        onDispose {
            ConsoleNav.active = false
            ConsoleNav.listener = null
            activity?.setBottomNavigationVisible(true)
            activity?.setMainToolbarVisible(true)
        }
    }
    LibraryAddGamesSheet(showAddGames, activity)

    val games = remember(items) { items.sortedByDescending { it.lastRunAt } }
    var gameIndex by remember { mutableIntStateOf(0) }
    if (games.isNotEmpty() && gameIndex >= games.size) gameIndex = games.size - 1
    val focused = games.getOrNull(gameIndex)
    val recent = remember(games) { games.take(10) }

    var screen by remember { mutableStateOf(DashboardScreen.HOME) }
    var navIndex by remember { mutableIntStateOf(NAV_HOME) }
    var zone by remember { mutableStateOf(Zone.CONTENT) }
    var contentRow by remember { mutableIntStateOf(0) }   // HOME: 0 shelf, 1 cards
    var cardIndex by remember { mutableIntStateOf(0) }
    var quickIndex by remember { mutableIntStateOf(0) }

    var menuTitle by remember { mutableStateOf<String?>(null) }
    var menuEntries by remember { mutableStateOf<List<MenuEntry>>(emptyList()) }
    var menuIndex by remember { mutableIntStateOf(0) }
    fun openMenu(title: String, entries: List<MenuEntry>) = run {
        menuTitle = title
        menuEntries = entries
        menuIndex = 0
    }
    fun closeMenu() { menuTitle = null }

    fun gameMenu(item: LibraryItem) = openMenu(item.name, listOf(
        MenuEntry(uiStr(R.string.console_play)) { callbacks.onRun(item.shortcutPath) },
        MenuEntry(uiStr(if (item.favorite) R.string.steam_ui_unfavorite else R.string.ui_favorite)) {
            callbacks.onAction(item.shortcutPath, LibraryComposeHost.ACTION_FAVORITE)
        },
        MenuEntry(uiStr(R.string.console_game_settings)) { callbacks.onAction(item.shortcutPath, LibraryComposeHost.ACTION_SETTINGS) },
        MenuEntry(uiStr(R.string.store_remove_library)) { callbacks.onAction(item.shortcutPath, LibraryComposeHost.ACTION_REMOVE) },
    ))

    fun mainMenu() = openMenu(uiStr(R.string.console_menu), listOf(
        MenuEntry(uiStr(R.string.ui_add_games)) { showAddGames.value = true },
        MenuEntry(uiStr(R.string.home_style_switch, homeStyleLabel(HomeStyle.STANDARD))) { onSwitchStyle() },
        MenuEntry(uiStr(R.string.containers)) { activity?.navigateToMainDestination(R.id.main_menu_containers) },
        MenuEntry(uiStr(R.string.input_controls)) { activity?.navigateToMainDestination(R.id.main_menu_input_controls) },
        MenuEntry(uiStr(R.string.settings)) { activity?.navigateToMainDestination(R.id.main_menu_settings) },
        MenuEntry(uiStr(R.string.about)) { activity?.showAboutDialog() },
    ))

    fun activateNav(index: Int) {
        when (index) {
            NAV_HOME -> { screen = DashboardScreen.HOME; zone = Zone.CONTENT; contentRow = 0 }
            NAV_LIBRARY -> onSwitchStyle()
            NAV_CONTAINERS, NAV_GRAPHICS -> activity?.navigateToMainDestination(R.id.main_menu_containers)
            NAV_INPUT -> activity?.navigateToMainDestination(R.id.main_menu_input_controls)
            NAV_QUICK -> { screen = DashboardScreen.QUICK; zone = Zone.CONTENT; quickIndex = 0 }
            NAV_ABOUT -> activity?.showAboutDialog()
        }
    }

    fun openContainers() {
        activity?.navigateToMainDestination(R.id.main_menu_containers)
    }

    fun handle(pad: Pad): Boolean {
        if (menuTitle != null) {
            when (pad) {
                Pad.UP -> menuIndex = (menuIndex - 1).coerceAtLeast(0)
                Pad.DOWN -> menuIndex = (menuIndex + 1).coerceAtMost(menuEntries.size - 1)
                Pad.A -> {
                    val entry = menuEntries.getOrNull(menuIndex)
                    closeMenu()
                    entry?.run?.invoke()
                }
                Pad.B, Pad.Y, Pad.START -> closeMenu()
                else -> {}
            }
            return true
        }
        if (screen == DashboardScreen.QUICK) {
            when (pad) {
                Pad.UP -> quickIndex = (quickIndex - 1).coerceAtLeast(0)
                Pad.DOWN -> quickIndex = (quickIndex + 1).coerceAtMost(2)
                Pad.LEFT -> zone = Zone.NAV
                Pad.A -> openContainers()
                Pad.B -> zone = Zone.NAV
                Pad.START -> mainMenu()
                else -> {}
            }
            return true
        }
        when (zone) {
            Zone.NAV -> when (pad) {
                Pad.UP -> navIndex = (navIndex - 1 + navEntries().size) % navEntries().size
                Pad.DOWN -> navIndex = (navIndex + 1) % navEntries().size
                Pad.A, Pad.RIGHT -> activateNav(navIndex)
                Pad.START -> mainMenu()
                else -> {}
            }
            Zone.CONTENT -> when (pad) {
                Pad.UP -> contentRow = 0
                Pad.DOWN -> contentRow = 1
                Pad.LEFT -> when {
                    contentRow == 1 && cardIndex > 0 -> cardIndex--
                    contentRow == 0 && gameIndex > 0 -> gameIndex--
                    else -> zone = Zone.NAV
                }
                Pad.RIGHT -> when {
                    contentRow == 1 && cardIndex < 1 -> cardIndex++
                    contentRow == 0 && gameIndex < games.size - 1 -> gameIndex++
                    else -> {}
                }
                Pad.A -> when {
                    contentRow == 1 && cardIndex == 0 -> onSwitchStyle()
                    contentRow == 1 -> activity?.navigateToMainDestination(R.id.main_menu_settings)
                    focused != null -> callbacks.onRun(focused.shortcutPath)
                    else -> showAddGames.value = true
                }
                Pad.X -> focused?.let { callbacks.onAction(it.shortcutPath, LibraryComposeHost.ACTION_FAVORITE) }
                Pad.Y -> focused?.let { gameMenu(it) }
                Pad.START -> mainMenu()
                Pad.B -> zone = Zone.NAV
                else -> {}
            }
        }
        return true
    }

    fun handleMove(dx: Int, dy: Int): Boolean {
        if (dx == 0 && dy == 0) return false
        if (dy < 0) handle(Pad.UP) else if (dy > 0) handle(Pad.DOWN)
        else if (dx < 0) handle(Pad.LEFT) else handle(Pad.RIGHT)
        return true
    }

    // Stick moves come from MainActivity (analog axes are not key events).
    DisposableEffect(screen, menuTitle) {
        ConsoleNav.listener = ConsoleNav.Listener { dx, dy -> handleMove(dx, dy) }
        onDispose { ConsoleNav.listener = null }
    }

    val focus = remember { FocusRequester() }
    fun takeFocus() = runCatching { focus.requestFocus() }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) takeFocus()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        repeat(3) {
            takeFocus()
            kotlinx.coroutines.delay(250)
        }
    }
    LaunchedEffect(menuTitle, showAddGames.value) {
        if (menuTitle == null && !showAddGames.value) takeFocus()
    }

    val nav = navEntries()
    Box(
        Modifier
            .fillMaxSize()
            .background(BG)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                val pad = padKey(event.nativeKeyEvent.keyCode) ?: return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) handle(pad) else true
            }
    ) {
        Row(Modifier.fillMaxSize()) {
            LeftNav(nav, navIndex, zone == Zone.NAV) { index ->
                navIndex = index
                activateNav(index)
            }
            Box(Modifier.weight(1f).fillMaxHeight().padding(start = 28.dp, end = 28.dp, top = 18.dp, bottom = 44.dp)) {
                when (screen) {
                    DashboardScreen.HOME -> HomeContent(
                        focused = focused,
                        recent = recent,
                        gameIndex = gameIndex,
                        zone = zone,
                        contentRow = contentRow,
                        cardIndex = cardIndex,
                        onSelectGame = { gameIndex = it; zone = Zone.CONTENT; contentRow = 0 },
                        onPlay = { focused?.let { callbacks.onRun(it.shortcutPath) } ?: run { showAddGames.value = true } },
                        onMyGames = onSwitchStyle,
                        onSettings = { activity?.navigateToMainDestination(R.id.main_menu_settings) },
                    )
                    DashboardScreen.QUICK -> QuickContent(
                        focused = focused,
                        zone = zone,
                        quickIndex = quickIndex,
                        onSelect = { quickIndex = it; zone = Zone.CONTENT },
                        onOpenContainers = { openContainers() },
                    )
                }
            }
        }
        ClockBar(Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 30.dp))
        HintBar(Modifier.align(Alignment.BottomCenter), screen)
        menuTitle?.let { title ->
            MenuOverlay(title, menuEntries, menuIndex,
                onPick = { i ->
                    val entry = menuEntries.getOrNull(i)
                    closeMenu()
                    entry?.run?.invoke()
                },
                onDismiss = { closeMenu() })
        }
    }
}

@Composable
private fun LeftNav(entries: List<NavEntry>, selected: Int, navFocused: Boolean, onPick: (Int) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.width(214.dp).fillMaxHeight()) {
    val compact = maxHeight < 360.dp
    Column(
        Modifier.fillMaxSize()
            .background(BG_SIDE)
            .padding(vertical = if (compact) 10.dp else 20.dp)
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(ACCENT),
                contentAlignment = Alignment.Center
            ) { Text("W", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
            Spacer(Modifier.width(10.dp))
            Text("Winlator", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
        entries.forEachIndexed { i, entry ->
            val on = i == selected
            Row(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 1.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) ACCENT else Color.Transparent)
                    .then(
                        if (on && navFocused) Modifier.border(BorderStroke(2.dp, FOCUS), RoundedCornerShape(10.dp))
                        else Modifier
                    )
                    .clickable { onPick(i) }
                    .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(entry.icon, null, tint = if (on) Color.White else TEXT_DIM, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    entry.label(),
                    color = if (on) Color.White else TEXT_DIM,
                    fontSize = if (compact) 13.sp else 15.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
    }
}

@Composable
private fun ClockBar(modifier: Modifier) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            kotlinx.coroutines.delay(15_000)
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Wifi, null, tint = TEXT_DIM, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            DateFormat.getTimeInstance(DateFormat.SHORT).format(now),
            color = TEXT_DIM,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun HomeContent(
    focused: LibraryItem?,
    recent: List<LibraryItem>,
    gameIndex: Int,
    zone: Zone,
    contentRow: Int,
    cardIndex: Int,
    onSelectGame: (Int) -> Unit,
    onPlay: () -> Unit,
    onMyGames: () -> Unit,
    onSettings: () -> Unit,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // Fit the whole dashboard into short landscape screens: hero and shelf share what the
        // fixed rows (label, shortcut cards) leave.
        val availH = (maxHeight - 144.dp).coerceAtLeast(230.dp)
        val heroH = availH * 0.55f
        val shelfH = availH * 0.45f
        Column(Modifier.fillMaxSize()) {
        Hero(focused, onPlay, Modifier.height(heroH))
        Spacer(Modifier.height(14.dp))
        Text(uiStr(R.string.ui_recent), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        RecentShelf(recent, gameIndex, zone == Zone.CONTENT && contentRow == 0, shelfH, onSelectGame)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
            ShortcutCard(
                title = uiStr(R.string.console_my_games),
                icon = Icons.Outlined.SportsEsports,
                color = Color(0xFF2A4C86),
                selected = zone == Zone.CONTENT && contentRow == 1 && cardIndex == 0,
                modifier = Modifier.weight(1f),
                onClick = onMyGames
            )
            ShortcutCard(
                title = uiStr(R.string.settings),
                icon = Icons.Outlined.Settings,
                color = Color(0xFF2C5B3F),
                selected = zone == Zone.CONTENT && contentRow == 1 && cardIndex == 1,
                modifier = Modifier.weight(1f),
                onClick = onSettings
            )
        }
        }
    }
}

@Composable
private fun Hero(item: LibraryItem?, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
    ) {
        val art = rememberArtwork(item?.let { it.bannerPath ?: it.coverPath ?: it.iconPath }, null, thumbnail = false)
        if (art != null) {
            Image(art.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.matchParentSize().background(BG_CARD))
        }
        Box(Modifier.matchParentSize().background(
            Brush.horizontalGradient(listOf(Color(0xF0101722), Color(0x990E1520), Color(0x000E1520)))
        ))
        Column(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 26.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                item?.name ?: uiStr(R.string.console_empty),
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item?.let {
                    (if (isInstalledLibraryItem(it)) "" else uiStr(R.string.console_not_installed) + "  ·  ") +
                        "${it.containerName}  ·  ${lastPlayed(it.lastRunAt)}"
                } ?: uiStr(R.string.console_empty_hint),
                color = TEXT_DIM,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = Color.White)
            ) {
                Text("▶  " + uiStr(R.string.console_play), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun lastPlayed(at: Long): String =
    if (at <= 0) uiStr(R.string.console_never_played)
    else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(at))

@Composable
private fun RecentShelf(
    games: List<LibraryItem>, selected: Int, focused: Boolean, shelfHeight: androidx.compose.ui.unit.Dp,
    onSelect: (Int) -> Unit,
) {
    val cardWidth = (shelfHeight.value * 0.60f).dp
    if (games.isEmpty()) {
        Box(
            Modifier.fillMaxWidth().height(shelfHeight).clip(RoundedCornerShape(14.dp)).background(BG_CARD),
            contentAlignment = Alignment.Center
        ) { Text(uiStr(R.string.console_empty), color = TEXT_DIM, fontSize = 15.sp) }
        return
    }
    val state = rememberLazyListState()
    LaunchedEffect(selected) { state.animateScrollToItem((selected - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(2.dp)
    ) {
        itemsIndexed(games, key = { _, it -> it.id }) { i, item ->
            val on = i == selected
            val scale by animateFloatAsState(if (on) 1.04f else 1f, label = "recent-card")
            val border = when {
                on && focused -> BorderStroke(3.dp, FOCUS)
                on -> BorderStroke(3.dp, ACCENT)
                else -> BorderStroke(1.dp, DIVIDER)
            }
            Column(
                Modifier.width(cardWidth)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(i) }
                    .border(border, RoundedCornerShape(12.dp))
                    .padding(6.dp)
            ) {
                CoverArt(item, Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(8.dp)))
                Spacer(Modifier.height(6.dp))
                Text(
                    item.name,
                    color = if (on) Color.White else TEXT_DIM,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(if (selected) 1.03f else 1f, label = "shortcut-card")
    Column(
        modifier.height(84.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(color)
            .then(if (selected) Modifier.border(BorderStroke(3.dp, FOCUS), RoundedCornerShape(16.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QuickContent(
    focused: LibraryItem?,
    zone: Zone,
    quickIndex: Int,
    onSelect: (Int) -> Unit,
    onOpenContainers: () -> Unit,
) {
    val rows = listOf(
        Triple(Icons.Outlined.Tune, uiStr(R.string.console_resolution), focused?.screenSize ?: "—"),
        Triple(Icons.Outlined.Home, uiStr(R.string.console_renderer), focused?.renderer ?: "—"),
        Triple(Icons.Outlined.SportsEsports, uiStr(R.string.console_performance), uiStr(R.string.console_follow_container)),
    )
    Column(Modifier.fillMaxSize()) {
        Text(uiStr(R.string.quick_settings), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            focused?.let { "${it.name}  ·  ${it.containerName}" } ?: uiStr(R.string.console_empty),
            color = TEXT_DIM, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(18.dp))
        rows.forEachIndexed { i, (icon, title, value) ->
            val selected = zone == Zone.CONTENT && i == quickIndex
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Color(0xFF1D3048) else BG_CARD)
                    .then(if (selected) Modifier.border(BorderStroke(2.dp, FOCUS), RoundedCornerShape(14.dp)) else Modifier)
                    .clickable { onSelect(i); onOpenContainers() }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, tint = ACCENT, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(value, color = TEXT_DIM, fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
                Text("›", color = TEXT_DIM, fontSize = 20.sp)
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(uiStr(R.string.console_settings_help), color = TEXT_DIM, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpenContainers,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = Color.White)
        ) { Text(uiStr(R.string.console_open_container_settings), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun HintBar(modifier: Modifier, screen: DashboardScreen) {
    val hints = listOf(
        "A" to uiStr(R.string.console_play_or_open),
        "B" to uiStr(R.string.console_back),
        "▲ ▼ ◀ ▶" to uiStr(R.string.console_move),
        "Start" to uiStr(R.string.console_menu),
    )
    Row(
        modifier.fillMaxWidth().background(Color.Black.copy(alpha = .45f)).padding(horizontal = 30.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for ((button, label) in hints) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(CircleShape)
                        .background(Color.White.copy(alpha = .18f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) { Text(button, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(6.dp))
                Text(label, color = Color.White.copy(alpha = .85f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CoverArt(item: LibraryItem, modifier: Modifier) {
    val art = rememberArtwork(
        item.coverPath ?: item.bannerPath ?: item.iconPath,
        item.fallbackIcon,
        thumbnail = true
    )
    if (art != null) {
        Image(art.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Color(0xFF22304A)))
    }
}

@Composable
private fun rememberArtwork(path: String?, fallback: Bitmap?, thumbnail: Boolean): Bitmap? {
    val revision = LibraryImageCache.revision
    val image by produceState(fallback, path, revision, thumbnail) {
        value = withContext(Dispatchers.IO) {
            (if (thumbnail) LibraryImageCache.loadThumbnail(path) else LibraryImageCache.load(path)) ?: fallback
        }
    }
    return image
}

@Composable
private fun MenuOverlay(
    title: String,
    entries: List<MenuEntry>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = BG_CARD,
            contentColor = Color.White,
            border = BorderStroke(1.dp, DIVIDER),
            modifier = Modifier.width(360.dp)
        ) {
            Column(Modifier.padding(vertical = 12.dp)) {
                Text(
                    title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TEXT_DIM,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                entries.forEachIndexed { i, entry ->
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (i == selected) Color.White.copy(alpha = .12f) else Color.Transparent)
                            .clickable { onPick(i) }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            entry.label,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
