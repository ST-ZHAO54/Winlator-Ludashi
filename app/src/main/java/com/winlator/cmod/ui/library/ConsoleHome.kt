package com.winlator.cmod.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/**
 * The library's home styles. STANDARD is the touch library (list or cover grid); RIBBON and TILES are
 * full-screen console-style homes that a controller drives completely (D-pad or left stick to move,
 * A to play, B to go back, X to favourite, Y for game options, L1/R1 for the category, Start for the
 * menu). All three show the same games, from every store.
 */
enum class HomeStyle { STANDARD, RIBBON, TILES;
    companion object {
        private const val KEY = "home-style"
        fun load(context: Context): HomeStyle =
            runCatching { valueOf(prefs(context).getString(KEY, STANDARD.name)!!) }.getOrDefault(STANDARD)
        fun save(context: Context, style: HomeStyle) { prefs(context).edit().putString(KEY, style.name).apply() }
        private fun prefs(context: Context) = context.getSharedPreferences("library_compose_state", Context.MODE_PRIVATE)
    }
}

internal fun homeStyleLabel(style: HomeStyle): String = when (style) {
    HomeStyle.STANDARD -> uiStr(R.string.home_style_standard)
    HomeStyle.RIBBON -> uiStr(R.string.home_style_ribbon)
    HomeStyle.TILES -> uiStr(R.string.home_style_tiles)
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
    val all = items.sortedWith(compareByDescending<LibraryItem> { isInstalledLibraryItem(it) }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    val out = ArrayList<ConsoleCategory>()
    out += ConsoleCategory(uiStr(R.string.console_all), all)
    val recent = items.filter { it.lastRunAt > 0 }.sortedByDescending { it.lastRunAt }
    if (recent.isNotEmpty()) out += ConsoleCategory(uiStr(R.string.ui_recent), recent)
    val favorites = all.filter { it.favorite }
    if (favorites.isNotEmpty()) out += ConsoleCategory(uiStr(R.string.console_favorites), favorites)
    val bySource = all.groupBy(::sourceOf)
    val sources = listOf("local" to uiStr(R.string.console_local), "steam" to "Steam", "gog" to "GOG") +
        LudashiStore.entries.map { it.id to it.title } + listOf("android" to uiStr(R.string.console_android))
    for ((id, title) in sources) bySource[id]?.takeIf { it.isNotEmpty() }?.let { out += ConsoleCategory(title, it) }
    return out
}

/** One entry of the in-home menus; the controller moves through them with up/down and A. */
private data class MenuEntry(val label: String, val run: () -> Unit)

@Composable
internal fun ConsoleHome(
    items: List<LibraryItem>,
    style: HomeStyle,
    callbacks: LibraryCallbacks,
    showAddGames: MutableState<Boolean>,
    onStyleChange: (HomeStyle) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    DisposableEffect(activity) {
        activity?.setBottomNavigationVisible(false)
        activity?.setMainToolbarVisible(false)
        onDispose {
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
    fun setIndex(value: Int) { current?.let { positions[it.title] = value.coerceIn(0, (games.size - 1).coerceAtLeast(0)) } }

    var menuTitle by remember { mutableStateOf<String?>(null) }
    var menuEntries by remember { mutableStateOf<List<MenuEntry>>(emptyList()) }
    var menuIndex by remember { mutableIntStateOf(0) }
    fun openMenu(title: String, entries: List<MenuEntry>) { menuTitle = title; menuEntries = entries; menuIndex = 0 }
    fun closeMenu() { menuTitle = null }

    fun gameMenu(item: LibraryItem) = openMenu(item.name, listOf(
        MenuEntry(uiStr(R.string.ui_play)) { callbacks.onRun(item.shortcutPath) },
        MenuEntry(uiStr(if (item.favorite) R.string.steam_ui_unfavorite else R.string.ui_favorite)) {
            callbacks.onAction(item.shortcutPath, LibraryComposeHost.ACTION_FAVORITE)
        },
        MenuEntry(uiStr(R.string.console_game_settings)) { callbacks.onAction(item.shortcutPath, LibraryComposeHost.ACTION_SETTINGS) },
        MenuEntry(uiStr(R.string.store_remove_library)) { callbacks.onAction(item.shortcutPath, LibraryComposeHost.ACTION_REMOVE) },
    ))

    fun mainMenu() = openMenu(uiStr(R.string.library), buildList {
        add(MenuEntry(uiStr(R.string.ui_add_games)) { showAddGames.value = true })
        for (other in HomeStyle.entries) if (other != style) {
            add(MenuEntry(uiStr(R.string.home_style_switch, homeStyleLabel(other))) { onStyleChange(other) })
        }
        add(MenuEntry(uiStr(R.string.containers)) { activity?.navigateToMainDestination(R.id.main_menu_containers) })
        add(MenuEntry(uiStr(R.string.input_controls)) { activity?.navigateToMainDestination(R.id.main_menu_input_controls) })
        add(MenuEntry(uiStr(R.string.settings)) { activity?.navigateToMainDestination(R.id.main_menu_settings) })
    })

    // In RIBBON the games run down the screen; in TILES they run across it.
    val nextKey = if (style == HomeStyle.RIBBON) Pad.DOWN else Pad.RIGHT
    val prevKey = if (style == HomeStyle.RIBBON) Pad.UP else Pad.LEFT
    val nextCategory = if (style == HomeStyle.RIBBON) Pad.RIGHT else Pad.R1
    val prevCategory = if (style == HomeStyle.RIBBON) Pad.LEFT else Pad.L1

    fun handle(pad: Pad): Boolean {
        if (menuTitle != null) {
            when (pad) {
                Pad.UP -> menuIndex = (menuIndex - 1).coerceAtLeast(0)
                Pad.DOWN -> menuIndex = (menuIndex + 1).coerceAtMost(menuEntries.size - 1)
                Pad.A -> { val entry = menuEntries.getOrNull(menuIndex); closeMenu(); entry?.run?.invoke() }
                Pad.B, Pad.Y, Pad.START -> closeMenu()
                else -> {}
            }
            return true
        }
        when (pad) {
            nextKey -> setIndex(index + 1)
            prevKey -> setIndex(index - 1)
            nextCategory, Pad.R1 -> category = (category + 1) % categories.size.coerceAtLeast(1)
            prevCategory, Pad.L1 -> category = (category - 1 + categories.size) % categories.size.coerceAtLeast(1)
            Pad.A -> focused?.let { callbacks.onRun(it.shortcutPath) } ?: run { showAddGames.value = true }
            Pad.X -> focused?.let { callbacks.onAction(it.shortcutPath, LibraryComposeHost.ACTION_FAVORITE) }
            Pad.Y -> focused?.let { gameMenu(it) }
            Pad.START -> mainMenu()
            Pad.B -> { if (index > 0) setIndex(0) else if (category != 0) category = 0 }
            // TILES: up/down have nothing to move between, so they change the category too.
            Pad.UP, Pad.DOWN, Pad.LEFT, Pad.RIGHT -> {
                if (pad == Pad.DOWN) category = (category + 1) % categories.size.coerceAtLeast(1)
                if (pad == Pad.UP) category = (category - 1 + categories.size) % categories.size.coerceAtLeast(1)
            }
        }
        return true
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Coming back from a game or a dialog: take the controller again.
    LaunchedEffect(menuTitle, showAddGames.value) { if (menuTitle == null && !showAddGames.value) runCatching { focus.requestFocus() } }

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
        when (style) {
            HomeStyle.RIBBON -> RibbonLayout(categories, category, games, index,
                onCategory = { category = it }, onItem = { i -> if (i == index) focused?.let { callbacks.onRun(it.shortcutPath) } else setIndex(i) },
                callbacks = callbacks)
            else -> TilesLayout(categories, category, games, index, focused,
                onCategory = { category = it }, onItem = { i -> if (i == index) focused?.let { callbacks.onRun(it.shortcutPath) } else setIndex(i) },
                onPlay = { focused?.let { callbacks.onRun(it.shortcutPath) } },
                onOptions = { focused?.let { gameMenu(it) } },
                callbacks = callbacks)
        }
        TopBar(onMenu = { mainMenu() })
        HintBar(Modifier.align(Alignment.BottomCenter), style)
        menuTitle?.let { title ->
            ConsoleMenuOverlay(title, menuEntries, menuIndex,
                onPick = { i -> val entry = menuEntries.getOrNull(i); closeMenu(); entry?.run?.invoke() },
                onDismiss = { closeMenu() })
        }
    }
}

@Composable
private fun rememberArtwork(path: String?, fallback: Bitmap?, thumbnail: Boolean): Bitmap? {
    val revision = LibraryImageCache.revision
    val image by produceState(fallback, path, revision, thumbnail) {
        value = withContext(Dispatchers.IO) {
            if (thumbnail) LibraryImageCache.loadThumbnail(path) else LibraryImageCache.load(path)
        } ?: fallback
    }
    return image
}

private fun tileArt(item: LibraryItem): String? =
    item.iconPath?.takeIf { it.endsWith(".user.png", true) } ?: item.coverPath ?: item.bannerPath ?: item.iconPath

private fun wideArt(item: LibraryItem): String? =
    item.bannerPath ?: item.iconPath?.takeIf { it.endsWith(".user.png", true) } ?: item.coverPath

@Composable
private fun BoxScope.Backdrop(item: LibraryItem?) {
    val art = rememberArtwork(item?.let(::wideArt), null, thumbnail = false)
    if (art != null) {
        Image(art.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, alpha = .35f)
    }
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x660A0C10), Color(0xE60A0C10), Color(0xFF0A0C10)))))
}

@Composable
private fun TopBar(onMenu: () -> Unit) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(15_000) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(uiStr(R.string.library), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(now), color = Color.White.copy(.8f), fontSize = 18.sp)
        Spacer(Modifier.width(18.dp))
        Surface(onClick = onMenu, shape = RoundedCornerShape(10.dp), color = Color.White.copy(.10f)) {
            Text(uiStr(R.string.console_menu), color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
        }
    }
}

@Composable
private fun HintBar(modifier: Modifier, style: HomeStyle) {
    val hints = buildList {
        add("A" to uiStr(R.string.ui_play))
        add("X" to uiStr(R.string.ui_favorite))
        add("Y" to uiStr(R.string.console_options))
        add(if (style == HomeStyle.RIBBON) "◀ ▶" to uiStr(R.string.console_switch_category) else "L1 R1" to uiStr(R.string.console_switch_category))
        add("Start" to uiStr(R.string.console_menu))
    }
    Row(
        modifier.fillMaxWidth().background(Color.Black.copy(.45f)).padding(horizontal = 28.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for ((button, label) in hints) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(.18f)).padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) { Text(button, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(6.dp))
            Text(label, color = Color.White.copy(.85f), fontSize = 13.sp)
        }
    }
}

@Composable
private fun CategoryStrip(categories: List<ConsoleCategory>, selected: Int, large: Boolean, onCategory: (Int) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(selected) { state.animateScrollToItem((selected - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(if (large) 30.dp else 10.dp)
    ) {
        itemsIndexed(categories) { i, c ->
            val on = i == selected
            if (large) {
                Text(
                    c.title,
                    color = if (on) Color.White else Color.White.copy(.45f),
                    fontSize = if (on) 26.sp else 18.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.clickable { onCategory(i) }.padding(vertical = 4.dp).animateContentSize()
                )
            } else {
                Surface(
                    onClick = { onCategory(i) },
                    shape = RoundedCornerShape(50),
                    color = if (on) Color.White else Color.White.copy(.10f)
                ) {
                    Text(c.title, color = if (on) Color.Black else Color.White, fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                }
            }
        }
    }
}

/** Categories across the top, the category's games down the screen; the selected game is large. */
@Composable
private fun RibbonLayout(
    categories: List<ConsoleCategory>, category: Int, games: List<LibraryItem>, index: Int,
    onCategory: (Int) -> Unit, onItem: (Int) -> Unit, callbacks: LibraryCallbacks
) {
    Column(Modifier.fillMaxSize().padding(top = 64.dp, bottom = 48.dp)) {
        CategoryStrip(categories, category, large = true, onCategory = onCategory)
        Spacer(Modifier.height(12.dp))
        if (games.isEmpty()) EmptyCategory() else RibbonList(games, index, category, onItem, callbacks)
    }
}

@Composable
private fun RibbonList(games: List<LibraryItem>, index: Int, category: Int, onItem: (Int) -> Unit, callbacks: LibraryCallbacks) {
    run {
        val state = rememberLazyListState()
        LaunchedEffect(index, category) { state.animateScrollToItem((index - 1).coerceAtLeast(0)) }
        LazyColumn(state = state, contentPadding = PaddingValues(start = 60.dp, end = 28.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(games, key = { _, it -> it.id }) { i, item ->
                RequestArtworkCompat(item, callbacks)
                val on = i == index
                val size by animateDpAsState(if (on) 96.dp else 56.dp, label = "ribbon")
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (on) Color.White.copy(.10f) else Color.Transparent)
                        .clickable { onItem(i) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Artwork(item, Modifier.size(size).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.name, color = Color.White, fontSize = if (on) 22.sp else 16.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (on) Subtitle(item)
                    }
                }
            }
        }
    }
}

/** A large hero for the selected game, a row of covers under it, and category tabs on top. */
@Composable
private fun TilesLayout(
    categories: List<ConsoleCategory>, category: Int, games: List<LibraryItem>, index: Int, focused: LibraryItem?,
    onCategory: (Int) -> Unit, onItem: (Int) -> Unit, onPlay: () -> Unit, onOptions: () -> Unit, callbacks: LibraryCallbacks
) {
    val portrait = LocalConfiguration.current.let { it.screenHeightDp > it.screenWidthDp }
    Column(Modifier.fillMaxSize().padding(top = 64.dp, bottom = 48.dp)) {
        CategoryStrip(categories, category, large = false, onCategory = onCategory)
        Spacer(Modifier.weight(1f))
        if (focused == null) { EmptyCategory(); Spacer(Modifier.weight(1f)) } else TilesBody(games, index, category, focused, portrait, onItem, onPlay, onOptions, callbacks)
    }
}

@Composable
private fun TilesBody(
    games: List<LibraryItem>, index: Int, category: Int, focused: LibraryItem, portrait: Boolean,
    onItem: (Int) -> Unit, onPlay: () -> Unit, onOptions: () -> Unit, callbacks: LibraryCallbacks
) {
    Column {
        Column(Modifier.padding(horizontal = 28.dp)) {
            Text(focused.name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Subtitle(focused)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(onClick = onPlay, shape = RoundedCornerShape(10.dp), color = Color.White) {
                    Text(uiStr(R.string.ui_play), color = Color.Black, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 9.dp))
                }
                Surface(onClick = onOptions, shape = RoundedCornerShape(10.dp), color = Color.White.copy(.14f)) {
                    Text(uiStr(R.string.console_options), color = Color.White, modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        val state = rememberLazyListState()
        LaunchedEffect(index, category) { state.animateScrollToItem((index - 1).coerceAtLeast(0)) }
        val tileWidth = if (portrait) 104.dp else 128.dp
        LazyRow(state = state, contentPadding = PaddingValues(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            itemsIndexed(games, key = { _, it -> it.id }) { i, item ->
                RequestArtworkCompat(item, callbacks)
                val on = i == index
                val width by animateDpAsState(if (on) tileWidth * 1.18f else tileWidth, label = "tile")
                Box(
                    Modifier.width(width).aspectRatio(.72f).clip(RoundedCornerShape(12.dp))
                        .border(if (on) BorderStroke(3.dp, Color.White) else BorderStroke(1.dp, Color.White.copy(.12f)), RoundedCornerShape(12.dp))
                        .clickable { onItem(i) }
                ) {
                    Artwork(item, Modifier.fillMaxSize())
                    if (item.favorite) Text("★", color = Color(0xFFFFD54F), fontSize = 16.sp, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
            }
        }
    }
}

@Composable
private fun Artwork(item: LibraryItem, modifier: Modifier) {
    val art = rememberArtwork(tileArt(item), item.fallbackIcon, thumbnail = true)
    Box(modifier.background(Color(0xFF1B1E25)), contentAlignment = Alignment.Center) {
        if (art != null) Image(art.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(item.name.take(1).uppercase(), color = Color.White.copy(.6f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Subtitle(item: LibraryItem) {
    val parts = buildList {
        if (item.containerName.isNotBlank()) add(item.containerName)
        add(if (item.lastRunAt > 0) uiStr(R.string.ui_stat_last_played) + " " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.lastRunAt))
            else uiStr(R.string.console_never_played))
    }
    Text(parts.joinToString(" · "), color = Color.White.copy(.7f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun EmptyCategory() {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        Text(uiStr(R.string.ui_no_games_in_this_section), color = Color.White.copy(.7f))
    }
}

@Composable
private fun ConsoleMenuOverlay(title: String, entries: List<MenuEntry>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(.55f)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF181B22), modifier = Modifier.widthIn(min = 260.dp, max = 420.dp).clickable(enabled = false) {}) {
            Column(Modifier.padding(vertical = 12.dp).heightIn(max = 480.dp)) {
                Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                entries.forEachIndexed { i, entry ->
                    val on = i == selected
                    Text(
                        entry.label,
                        color = if (on) Color.Black else Color.White,
                        fontSize = 16.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) Color.White else Color.Transparent)
                            .clickable { onPick(i) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
