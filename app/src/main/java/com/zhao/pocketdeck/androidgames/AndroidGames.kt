// SPDX-License-Identifier: GPL-3.0-only
// Adapted from Bannerlator's Android games (The412Banner/Bannerlator, GPL-3.0).

package com.zhao.pocketdeck.androidgames

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import com.zhao.pocketdeck.ui.library.LibraryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Android games and apps in the game library ("+" → Android game or app). Each entry only names an
 * installed package; tapping it starts the app the normal Android way, as its own task. Nothing runs
 * inside Ludashi and no Wine container is involved.
 *
 * Entries live in `files/android-games/entries.json`, with a portrait cover and a square icon per
 * package beside it. Library items use `android://<package>` paths, which the library handles itself
 * (see LibraryComposeHost), so no Wine shortcut code ever sees them.
 */
object AndroidGames {
    private const val TAG = "AndroidGames"
    const val SCHEME = "android://"
    private const val DIR = "android-games"
    private const val ENTRIES = "entries.json"

    data class Entry(
        val packageName: String,
        val label: String,
        /** Launcher activity class, kept as a fallback for the launch. */
        val activity: String,
        val favorite: Boolean = false,
        val lastRunAt: Long = 0L,
        val addedAt: Long = 0L,
    )

    data class InstalledApp(
        val packageName: String,
        val label: String,
        val activity: String,
        val isGame: Boolean,
    )

    enum class LaunchResult { STARTED, NOT_INSTALLED, FAILED }

    private val mutable = MutableStateFlow<List<Entry>?>(null)
    /** Null until the first [load]. */
    val entries: StateFlow<List<Entry>?> = mutable.asStateFlow()
    private val lock = Any()

    fun isAndroidPath(path: String?): Boolean = path != null && path.startsWith(SCHEME)
    fun packageOf(path: String): String = Uri.decode(path.removePrefix(SCHEME))
    fun pathOf(pkg: String): String = SCHEME + Uri.encode(pkg)

    private fun home(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }
    private fun coverFile(context: Context, pkg: String) = File(home(context), "covers/$pkg.png")
    private fun iconFile(context: Context, pkg: String) = File(home(context), "icons/$pkg.png")

    /** Reads the entries once per process; later calls return what is in memory. Blocking. */
    fun load(context: Context): List<Entry> {
        mutable.value?.let { return it }
        synchronized(lock) {
            mutable.value?.let { return it }
            val file = File(home(context), ENTRIES)
            val list = ArrayList<Entry>()
            if (file.isFile) runCatching {
                val array = JSONArray(file.readText())
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    val pkg = o.optString("package")
                    if (pkg.isEmpty()) continue
                    list += Entry(pkg, o.optString("label", pkg), o.optString("activity"),
                        o.optBoolean("favorite"), o.optLong("lastRunAt"), o.optLong("addedAt"))
                }
            }.onFailure { Log.w(TAG, "could not read $file", it) }
            mutable.value = list
            return list
        }
    }

    private fun save(context: Context, list: List<Entry>) {
        val array = JSONArray()
        for (e in list) array.put(JSONObject()
            .put("package", e.packageName).put("label", e.label).put("activity", e.activity)
            .put("favorite", e.favorite).put("lastRunAt", e.lastRunAt).put("addedAt", e.addedAt))
        val file = File(home(context), ENTRIES)
        val temp = File(file.path + ".tmp")
        runCatching {
            temp.writeText(array.toString(2))
            if (!temp.renameTo(file)) { file.delete(); temp.renameTo(file) }
        }.onFailure { Log.w(TAG, "could not write $file", it) }
        mutable.value = list
    }

    private fun update(context: Context, change: (List<Entry>) -> List<Entry>) {
        synchronized(lock) { save(context, change(load(context))) }
    }

    /** The library cards for the entries. Blocking (checks the art files). */
    fun items(context: Context, list: List<Entry>): List<LibraryItem> = list.map { e ->
        val cover = coverFile(context, e.packageName).takeIf { it.isFile }?.path
        val icon = iconFile(context, e.packageName).takeIf { it.isFile }?.path
        LibraryItem(
            id = "android-${e.packageName}",
            shortcutPath = pathOf(e.packageName),
            name = e.label,
            containerName = "Android",
            coverPath = cover,
            bannerPath = null,
            iconPath = icon,
            fallbackIcon = null,
            favorite = e.favorite,
            lastRunAt = e.lastRunAt,
        )
    }

    /**
     * Every app with a launcher entry (phone launcher, or TV launcher for apps that only have that),
     * minus Ludashi itself, sorted by label. Blocking. The manifest's <queries> makes these visible
     * on newer target SDKs; the current target, 28, sees them anyway.
     */
    fun listInstalledApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val self = context.packageName
        val found = LinkedHashMap<String, InstalledApp>()
        for (category in arrayOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER)) {
            val query = Intent(Intent.ACTION_MAIN).addCategory(category)
            val infos = runCatching { pm.queryIntentActivities(query, 0) }.getOrDefault(emptyList())
            for (ri in infos) {
                val ai = ri.activityInfo ?: continue
                val pkg = ai.packageName ?: continue
                if (pkg == self || pkg in found) continue
                val label = runCatching { ri.loadLabel(pm)?.toString() }.getOrNull()?.trim().orEmpty()
                found[pkg] = InstalledApp(pkg, label.ifEmpty { pkg }, ai.name, isGame(ai.applicationInfo))
            }
        }
        return found.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    /** What Android itself marks as a game: the Play category, or the older isGame manifest flag. */
    @Suppress("DEPRECATION")
    fun isGame(app: ApplicationInfo?): Boolean {
        if (app == null) return false
        return app.category == ApplicationInfo.CATEGORY_GAME || (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0
    }

    private val iconCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** The app's icon as a [sizePx] square bitmap, cached. Blocking; null when the app is gone. */
    fun iconBitmap(context: Context, pkg: String, sizePx: Int): Bitmap? {
        val key = "$pkg@$sizePx"
        iconCache.get(key)?.let { return it }
        val drawable = try {
            context.packageManager.getApplicationIcon(pkg)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        val bmp = runCatching { drawable.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
        iconCache.put(key, bmp)
        return bmp
    }

    /** Portrait 2:3 tile like the other covers, the app icon centred on it. */
    private fun portraitTile(context: Context, pkg: String): Bitmap? {
        val icon = iconBitmap(context, pkg, 216) ?: return null
        val tile = Bitmap.createBitmap(360, 540, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        canvas.drawColor(0xFF1B1B1B.toInt())
        canvas.drawBitmap(icon, 72f, 162f, null)
        return tile
    }

    private fun writePng(bitmap: Bitmap, file: File) {
        runCatching {
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.onFailure { Log.w(TAG, "could not write $file", it) }
    }

    /** Adds the apps (skipping ones already listed) with their art. Blocking; returns how many were added. */
    fun add(context: Context, apps: List<InstalledApp>): Int {
        val now = System.currentTimeMillis()
        var added = 0
        for (app in apps) {
            portraitTile(context, app.packageName)?.let { writePng(it, coverFile(context, app.packageName)) }
            iconBitmap(context, app.packageName, 192)?.let { writePng(it, iconFile(context, app.packageName)) }
        }
        update(context) { list ->
            val known = list.map { it.packageName }.toHashSet()
            val fresh = apps.filter { known.add(it.packageName) }.map { Entry(it.packageName, it.label, it.activity, addedAt = now) }
            added = fresh.size
            list + fresh
        }
        return added
    }

    fun remove(context: Context, pkg: String) {
        update(context) { list -> list.filter { it.packageName != pkg } }
        coverFile(context, pkg).delete()
        iconFile(context, pkg).delete()
    }

    fun toggleFavorite(context: Context, pkg: String) {
        update(context) { list -> list.map { if (it.packageName == pkg) it.copy(favorite = !it.favorite) else it } }
    }

    fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getApplicationInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Starts the app as its own task, the way its own launcher icon would. Ludashi stays in the background. */
    fun launch(context: Context, pkg: String): LaunchResult {
        if (!isInstalled(context, pkg)) return LaunchResult.NOT_INSTALLED
        val pm = context.packageManager
        val entry = load(context).firstOrNull { it.packageName == pkg }
        val intent = pm.getLaunchIntentForPackage(pkg)
            ?: pm.getLeanbackLaunchIntentForPackage(pkg)
            ?: entry?.activity?.takeIf { it.isNotEmpty() }?.let {
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(pkg, it)
            }
            ?: return LaunchResult.FAILED
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            update(context) { list -> list.map { if (it.packageName == pkg) it.copy(lastRunAt = System.currentTimeMillis()) else it } }
            LaunchResult.STARTED
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "no activity for $pkg", e)
            LaunchResult.FAILED
        } catch (e: SecurityException) {
            Log.w(TAG, "not allowed to start $pkg", e)
            LaunchResult.FAILED
        }
    }

    /** Opens Android's own settings page for the app (storage, permissions, uninstall). */
    fun openAppInfo(context: Context, pkg: String) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { Log.w(TAG, "no app info screen for $pkg", it) }
    }
}
