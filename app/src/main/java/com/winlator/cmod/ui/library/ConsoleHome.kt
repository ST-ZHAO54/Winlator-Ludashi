package com.winlator.cmod.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.winlator.cmod.androidgames.AndroidGames
import com.winlator.cmod.stores.LudashiStore
import com.winlator.cmod.ui.uiStr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Main-library home styles. CONSOLE is the controller-first, horizontal home (the default);
 * STANDARD is the touch library (list or cover grid).
 */
enum class HomeStyle {
    CONSOLE, STANDARD;

    companion object {
        private const val KEY = "home-style"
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

private data class ConsoleCategory(val title: String, val items: List<LibraryItem>)

private enum class Pad { LEFT, RIGHT, UP, DOWN, A, B, X, Y, L1, R1, START }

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

private fun sourceOf(item: LibraryItem): String = when {
    AndroidGames.isAndroidPath(item.shortcutPath) -> "android"
    item.steamAppId != null || item.shortcutPath.startsWith("steam://") -> "steam"
    item.shortcutPath.startsWith("gog://") -> "gog"
    else -> LudashiStore.fromPath(item.shortcutPath)?.id ?: "local"
}

private fun buildCategories(items: List<LibraryItem>): List<ConsoleCategory> {
    val all = items.sortedWith(
        compareByDescending<LibraryItem> { isInstalledLibraryItem(it) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
    )
    val out = ArrayList<ConsoleCategory>()
    out += ConsoleCategory(uiStr(R.string.console_all), all)
    val recent = items.filter { it.lastRunAt > 0 }.sortedByDescending { it.lastRunAt }
    if (recent.isNotEmpty()) out += ConsoleCategory(uiStr(R.string.ui_recent), recent)
    val favorites = all.filter { it.favorite }
    if (favorites.isNotEmpty()) out += ConsoleCategory(uiStr(R.string.console_favorites), favorites)
    val bySource = all.groupBy(::sourceOf)
    val sources = listOf("local" to uiStr(R.string.console_local), "steam" to "Steam", "gog" to "GOG") +
        LudashiStore.entries.map { it.id to it.title } +
        listOf("android" to uiStr(R.string.console_android))
    for ((id, title) in sources) bySource[id]?.takeIf { it.isNotEmpty() }?.let { out += ConsoleCategory(title, it) }
    return out
}

private data class MenuEntry(val label: String, val run: () -> Unit)

/**
 * The console home: category tabs on top, one horizontal shelf of covers, the focused game's
 * artwork as the backdrop. Everything the controller needs is on the horizontal axis.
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

    val categories = remember(items) { buildCategories(items) }
    var category by remember { mutableIntStateOf(0) }
    if (category >= categories.size) category = 0
    val positions = remember { mutableStateMapOf<String, Int>() }
    val current = categories.getOrNull(category)
    val games = current?.items.orEmpty()
    val index = (positions[current?.title] ?: 0).coerceIn(0, (games.size - 1).coerceAtLeast(0))
    val focused = games.getOrNull(index)

    fun setIndex(value: Int) {
        current?.let { positions[it.title] = value.coerceIn(0, (games.size - 1).coerceAtLeast(0)) }
    }
    fun stepGame(delta: Int) = setIndex(index + delta)
    fun stepCategory(delta: Int) {
        if (categories.isNotEmpty()) category = (category + delta + categories.size) % categories.size
    }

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
    ))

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
        when (pad) {
            Pad.LEFT -> stepGame(-1)
            Pad.RIGHT -> stepGame(1)
            Pad.UP -> stepCategory(-1)
            Pad.DOWN -> stepCategory(1)
            Pad.L1 -> stepCategory(-1)
            Pad.R1 -> stepCategory(1)
            Pad.A -> focused?.let { callbacks.onRun(it.shortcutPath) } ?: run { showAddGames.value = true }
            Pad.X -> focused?.let { callbacks.onAction(it.shortcutPath, LibraryComposeHost.ACTION_FAVORITE) }
            Pad.Y -> focused?.let { gameMenu(it) }
            Pad.START -> mainMenu()
            Pad.B -> {
                if (index > 0) setIndex(0) else if (category != 0) category = 0
            }
        }
        return true
    }

    fun handleMove(dx: Int, dy: Int): Boolean {
        if (dx == 0 && dy == 0) return false
        if (menuTitle != null) {
            if (dy < 0) handle(Pad.UP) else if (dy > 0) handle(Pad.DOWN)
        } else if (dx != 0) {
            handle(if (dx < 0) Pad.LEFT else Pad.RIGHT)
        } else {
            handle(if (dy < 0) Pad.UP else Pad.DOWN)
        }
        return true
    }

    // Stick moves come from MainActivity (analog axes are not key events).
    DisposableEffect(categories, menuTitle) {
        ConsoleNav.listener = ConsoleNav.Listener { dx, dy -> handleMove(dx, dy) }
        onDispose { ConsoleNav.listener = null }
    }

    val focus = remember { FocusRequester() }
    fun takeFocus() = runCatching { focus.requestFocus() }
    // The ComposeView may not own window focus on the first frames; retry briefly.
    LaunchedEffect(Unit) {
        repeat(3) {
            takeFocus()
            kotlinx.coroutines.delay(250)
        }
    }
    LaunchedEffect(menuTitle, showAddGames.value) {
        if (menuTitle == null && !showAddGames.value) takeFocus()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                val pad = padKey(event.nativeKeyEvent.keyCode) ?: return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) handle(pad) else true
            }
    ) {
        Backdrop(focused)
        Column(Modifier.fillMaxSize()) {
            TopBar(
                onMenu = { mainMenu() },
                onSwitchStyle = onSwitchStyle,
            )
            CategoryStrip(categories, category) { i -> category = i }
            Spacer(Modifier.weight(1f))
            Hero(focused, index, games.size)
            Spacer(Modifier.height(14.dp))
            if (games.isEmpty()) EmptyShelf { showAddGames.value = true }
            else GameShelf(games, index, callbacks) { i ->
                if (i == index) focused?.let { callbacks.onRun(it.shortcutPath) } else setIndex(i)
            }
            Spacer(Modifier.height(16.dp))
            HintBar()
        }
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
private fun BoxScope.Backdrop(item: LibraryItem?) {
    val art = rememberArtwork(item?.let { it.bannerPath ?: it.coverPath }, null, thumbnail = false)
    if (art != null) {
        Image(art.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alpha = .30f)
    }
    Box(Modifier.matchParentSize().background(
        Brush.verticalGradient(listOf(Color(0x330A0C10), Color(0xCC0A0C10), Color(0xFF0A0C10)))
    ))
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
private fun TopBar(onMenu: () -> Unit, onSwitchStyle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(uiStr(R.string.library), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Surface(
            onClick = onSwitchStyle,
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = .08f)
        ) {
            Text(homeStyleLabel(HomeStyle.STANDARD), color = Color.White.copy(alpha = .85f),
                fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
        }
        Spacer(Modifier.width(12.dp))
        Surface(
            onClick = onMenu,
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = .12f)
        ) {
            Text(uiStr(R.string.console_menu), color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
        }
    }
}

@Composable
private fun CategoryStrip(categories: List<ConsoleCategory>, selected: Int, onCategory: (Int) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(selected) { state.animateScrollToItem((selected - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        itemsIndexed(categories) { i, c ->
            val on = i == selected
            Text(
                c.title,
                color = if (on) Color.White else Color.White.copy(alpha = .45f),
                fontSize = if (on) 24.sp else 17.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.clickable { onCategory(i) }.padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun Hero(item: LibraryItem?, index: Int, total: Int) {
    Column(Modifier.padding(horizontal = 30.dp)) {
        Text(
            item?.name ?: uiStr(R.string.console_empty),
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (item != null && total > 0) {
            Text(
                "${item.containerName}  ·  ${index + 1} / $total",
                color = Color.White.copy(alpha = .6f),
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun EmptyShelf(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().height(230.dp).clickable { onAdd() },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(uiStr(R.string.console_empty), color = Color.White.copy(alpha = .8f), fontSize = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text(uiStr(R.string.console_empty_hint), color = Color.White.copy(alpha = .55f), fontSize = 14.sp)
    }
}

@Composable
private fun GameShelf(games: List<LibraryItem>, index: Int, callbacks: LibraryCallbacks, onItem: (Int) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(index, games.size) { state.animateScrollToItem((index - 1).coerceAtLeast(0)) }
    val accent = MaterialTheme.colorScheme.primary
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 30.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.height(236.dp)
    ) {
        itemsIndexed(games, key = { _, it -> it.id }) { i, item ->
            RequestArtworkCompat(item, callbacks)
            val on = i == index
            Column(
                Modifier.width(if (on) 168.dp else 150.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onItem(i) }
                    .border(
                        BorderStroke(if (on) 3.dp else 1.dp, if (on) accent else Color.White.copy(alpha = .18f)),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(6.dp)
            ) {
                CoverArt(item, Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.height(6.dp))
                Text(
                    item.name,
                    color = if (on) Color.White else Color.White.copy(alpha = .75f),
                    fontSize = if (on) 14.sp else 13.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
        Box(modifier.background(Color(0xFF1A1F29)))
    }
}

@Composable
private fun HintBar() {
    val hints = listOf(
        "◀ ▶" to uiStr(R.string.console_switch_game),
        "▲ ▼" to uiStr(R.string.console_switch_category),
        "A" to uiStr(R.string.console_play),
        "X" to uiStr(R.string.ui_favorite),
        "Y" to uiStr(R.string.console_options),
        "Start" to uiStr(R.string.console_menu),
    )
    Row(
        Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .45f)).padding(horizontal = 30.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for ((button, label) in hints) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = .18f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) { Text(button, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(6.dp))
                Text(label, color = Color.White.copy(alpha = .85f), fontSize = 13.sp)
            }
        }
    }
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
            color = Color(0xFF141821),
            contentColor = Color.White,
            border = BorderStroke(1.dp, Color.White.copy(alpha = .12f)),
            modifier = Modifier.width(340.dp)
        ) {
            Column(Modifier.padding(vertical = 12.dp)) {
                Text(
                    title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = .7f),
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
                        Text(entry.label, color = Color.White, fontSize = 16.sp,
                            fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}
