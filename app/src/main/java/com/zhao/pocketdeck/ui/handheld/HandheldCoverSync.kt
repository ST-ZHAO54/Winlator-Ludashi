package com.zhao.pocketdeck.ui.handheld

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Environment
import android.util.Log
import androidx.preference.PreferenceManager
import com.google.gson.GsonBuilder
import com.zhao.pocketdeck.bigpicture.steamgrid.SteamGridDBApi
import com.zhao.pocketdeck.bigpicture.steamgrid.SteamGridGridsResponse
import com.zhao.pocketdeck.bigpicture.steamgrid.SteamGridGridsResponseDeserializer
import com.zhao.pocketdeck.core.FileUtils
import com.zhao.pocketdeck.ui.library.LibraryImageCache
import okhttp3.OkHttpClient
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Dual-source artwork sync engine for PocketDeck.
 *
 * 1. SteamGridDB (uses user custom API key if enabled, otherwise the repo's existing key).
 *    Tries "alternate" style first and falls back to any style when empty.
 * 2. Steam Store public search fallback (supports both Chinese and English game titles
 *    with zero API key requirement).
 *
 * Writes atomically into Winlator/covers/<baseName>.png and Winlator/banners/<baseName>.png
 * so existing Winlator artwork paths and HandheldBlurCache stay 100% compatible.
 */
object HandheldCoverSync {
    private const val TAG = "HandheldCoverSync"
    const val PREF_AUTO_SYNC_COVERS = "auto_download_game_artwork"
    private const val PREF_ENABLE_CUSTOM_KEY = "enable_custom_api_key"
    private const val PREF_CUSTOM_KEY = "custom_api_key"
    private const val STEAMGRID_BASE_URL = "https://www.steamgriddb.com/api/v2/"
    private const val DEFAULT_STEAMGRID_KEY = "0324c52513634547a7b32d6d323635d0"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val steamGridApi: SteamGridDBApi by lazy {
        val gson = GsonBuilder()
            .registerTypeAdapter(
                SteamGridGridsResponse::class.java,
                SteamGridGridsResponseDeserializer()
            )
            .create()
        Retrofit.Builder()
            .baseUrl(STEAMGRID_BASE_URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(SteamGridDBApi::class.java)
    }

    data class SyncResult(
        val coverUpdated: Boolean,
        val bannerUpdated: Boolean,
        val source: String
    ) {
        val anyUpdated: Boolean get() = coverUpdated || bannerUpdated
    }

    fun isAutoSyncEnabled(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        return prefs.getBoolean(PREF_AUTO_SYNC_COVERS, true)
    }

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        prefs.edit().putBoolean(PREF_AUTO_SYNC_COVERS, enabled).apply()
    }

    private fun resolveSteamGridKey(context: Context): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        if (prefs.getBoolean(PREF_ENABLE_CUSTOM_KEY, false)) {
            val custom = prefs.getString(PREF_CUSTOM_KEY, "")?.trim().orEmpty()
            if (custom.isNotEmpty()) return custom
        }
        return DEFAULT_STEAMGRID_KEY
    }

    private fun getArtworkDir(subDir: String): File {
        val dir = File(Environment.getExternalStorageDirectory(), "Winlator/$subDir")
        if (!dir.exists()) dir.mkdirs()
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        return dir
    }

    /** Clean common local PC shortcut noise before searching online artwork APIs. */
    fun cleanGameTitle(raw: String): String {
        var s = raw.trim()
        s = s.replace(Regex("\\.(exe|lnk|desktop)$", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("\\[[^\\]]*\\]"), " ")
        s = s.replace(Regex("\\([^\\)]*\\)"), " ")
        s = s.replace(Regex("[._]+"), " ")
        s = s.replace(
            Regex("\\b(v?\\d+\\.\\d+(?:\\.\\d+)*|goty|repack|portable|build|edition|remastered|definitive|deluxe|complete)\\b", RegexOption.IGNORE_CASE),
            " "
        )
        s = s.replace(Regex("\\s+"), " ").trim()
        return s.ifEmpty { raw.trim() }
    }

    /**
     * Synchronously fetch missing (or forced) cover & banner artwork for a single game.
     * Must be called on a background thread.
     */
    fun syncGame(
        context: Context,
        shortcutPath: String,
        gameName: String,
        force: Boolean = false
    ): SyncResult {
        val baseName = FileUtils.getBasename(shortcutPath)
        val coverFile = File(getArtworkDir("covers"), "$baseName.png")
        val bannerFile = File(getArtworkDir("banners"), "$baseName.png")

        val needCover = force || !coverFile.isFile
        val needBanner = force || !bannerFile.isFile
        if (!needCover && !needBanner) {
            return SyncResult(coverUpdated = false, bannerUpdated = false, source = "cached")
        }

        val query = cleanGameTitle(gameName)
        var coverOk = false
        var bannerOk = false
        var source = "none"

        // 1. Primary: SteamGridDB (using existing repo API & key)
        val sgKey = resolveSteamGridKey(context)
        if (sgKey.isNotEmpty()) {
            val sgGameId = searchSteamGridGameId(sgKey, query)
                ?: if (query != gameName.trim()) searchSteamGridGameId(sgKey, gameName.trim()) else null
            if (sgGameId != null) {
                if (needCover) {
                    val url = findSteamGridUrl(sgKey, sgGameId, "600x900", "alternate")
                        ?: findSteamGridUrl(sgKey, sgGameId, "600x900", null)
                    if (url != null && downloadAndSavePng(url, coverFile)) {
                        coverOk = true
                        source = "SteamGridDB"
                    }
                }
                if (needBanner) {
                    val url = findSteamGridUrl(sgKey, sgGameId, "920x430", "alternate")
                        ?: findSteamGridUrl(sgKey, sgGameId, "920x430", null)
                        ?: findSteamGridUrl(sgKey, sgGameId, "460x215", null)
                    if (url != null && downloadAndSavePng(url, bannerFile)) {
                        bannerOk = true
                        source = "SteamGridDB"
                    }
                }
            }
        }

        // 2. Fallback: Steam Store public search (zero API key, supports Chinese & English names)
        if ((needCover && !coverOk) || (needBanner && !bannerOk)) {
            val appId = searchSteamStoreAppId(query, "schinese", "CN")
                ?: searchSteamStoreAppId(query, "english", "US")
                ?: if (query != gameName.trim()) searchSteamStoreAppId(gameName.trim(), "english", "US") else null
            if (appId != null) {
                if (needCover && !coverOk) {
                    val verticalUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/library_600x900.jpg"
                    val headerUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/header.jpg"
                    if (downloadAndSavePng(verticalUrl, coverFile) || downloadAndSavePng(headerUrl, coverFile)) {
                        coverOk = true
                        if (source == "none") source = "SteamStore"
                    }
                }
                if (needBanner && !bannerOk) {
                    val headerUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/header.jpg"
                    if (downloadAndSavePng(headerUrl, bannerFile)) {
                        bannerOk = true
                        if (source == "none") source = "SteamStore"
                    }
                }
            }
        }

        if (coverOk || bannerOk) {
            LibraryImageCache.notifyArtworkChanged()
        }
        return SyncResult(coverOk, bannerOk, source)
    }

    private fun searchSteamGridGameId(apiKey: String, query: String): Int? = runCatching {
        val resp = steamGridApi.searchGame("Bearer $apiKey", query).execute()
        val data = resp.body()?.data
        if (resp.isSuccessful && !data.isNullOrEmpty()) data[0].id else null
    }.onFailure {
        Log.w(TAG, "SteamGridDB search failed for '$query': ${it.message}")
    }.getOrNull()

    private fun findSteamGridUrl(
        apiKey: String,
        gameId: Int,
        dimensions: String,
        styles: String?
    ): String? = runCatching {
        val resp = steamGridApi.getGridsByGameId("Bearer $apiKey", gameId, styles, dimensions, "static").execute()
        val data = resp.body()?.data
        if (resp.isSuccessful && !data.isNullOrEmpty()) data[0].url else null
    }.onFailure {
        Log.w(TAG, "SteamGridDB grid failed ($gameId, $dimensions): ${it.message}")
    }.getOrNull()

    private fun searchSteamStoreAppId(query: String, lang: String, cc: String): Int? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://store.steampowered.com/api/storesearch/?term=$encoded&l=$lang&cc=$cc"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "PocketDeck/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val items = JSONObject(body).optJSONArray("items") ?: return@runCatching null
            if (items.length() == 0) return@runCatching null
            items.getJSONObject(0).optInt("id", -1).takeIf { it > 0 }
        } finally {
            conn.disconnect()
        }
    }.onFailure {
        Log.w(TAG, "Steam Store search failed for '$query': ${it.message}")
    }.getOrNull()

    private fun downloadAndSavePng(url: String, destFile: File): Boolean = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PocketDeck/1.0")
        }
        val bmp: Bitmap?
        try {
            if (conn.responseCode !in 200..299) return@runCatching false
            bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            conn.disconnect()
        }
        if (bmp == null) return@runCatching false

        val parent = destFile.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val pending = File(parent, "${destFile.name}.download")
        try {
            FileOutputStream(pending).use { fos ->
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)) {
                    throw IllegalStateException("PNG encode failed")
                }
            }
            if (destFile.exists()) destFile.delete()
            if (!pending.renameTo(destFile)) {
                throw IllegalStateException("Rename failed")
            }
            true
        } finally {
            bmp.recycle()
            if (pending.exists()) pending.delete()
        }
    }.onFailure {
        Log.w(TAG, "Download failed ($url): ${it.message}")
    }.getOrDefault(false)
}
