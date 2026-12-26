// SPDX-License-Identifier: GPL-3.0-only
// Adapted from Bannerlator's Android game picker (The412Banner/Bannerlator, GPL-3.0).

package com.zhao.pocketdeck.ui.library

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.androidgames.AndroidGames
import com.zhao.pocketdeck.ui.uiStr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "+" → Android game or app: pick apps installed on this device to list in the library. A search
 * field and a Games / All apps filter; nothing is written until Add.
 */
@Composable
internal fun AndroidGamePickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AndroidGames.InstalledApp>?>(null) }
    var alreadyAdded by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(Unit) {
        val (known, installed) = withContext(Dispatchers.IO) {
            AndroidGames.load(appContext).map { it.packageName }.toSet() to AndroidGames.listInstalledApps(appContext)
        }
        alreadyAdded = known
        apps = installed
    }
    var query by remember { mutableStateOf("") }
    var gamesOnly by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var adding by remember { mutableStateOf(false) }

    val all = apps.orEmpty()
    val shown = remember(all, query, gamesOnly) {
        val q = query.trim()
        all.filter { app ->
            (!gamesOnly || app.isGame) &&
                (q.isEmpty() || app.label.contains(q, ignoreCase = true) || app.packageName.contains(q, ignoreCase = true))
        }
    }
    val chosen = all.filter { it.packageName in selected }

    AlertDialog(
        modifier = Modifier.fillMaxWidth(0.94f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = { if (!adding) onDismiss() },
        title = { Text(uiStr(R.string.android_games_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(uiStr(R.string.android_games_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = gamesOnly, onClick = { gamesOnly = true }, label = { Text(uiStr(R.string.android_games_games)) })
                    FilterChip(selected = !gamesOnly, onClick = { gamesOnly = false }, label = { Text(uiStr(R.string.android_games_all_apps)) })
                }
                if (apps == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(uiStr(R.string.android_games_loading), style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text(
                        if (gamesOnly) uiStr(R.string.android_games_count_games, shown.size)
                        else uiStr(R.string.android_games_count_apps, shown.size),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (shown.isEmpty() && gamesOnly && query.isBlank()) {
                        Text(
                            uiStr(R.string.android_games_try_all),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(shown, key = { it.packageName }) { app ->
                            val added = app.packageName in alreadyAdded
                            AndroidAppRow(
                                app = app,
                                checked = added || app.packageName in selected,
                                alreadyAdded = added,
                                enabled = !added && !adding,
                                onToggle = {
                                    selected = if (app.packageName in selected) selected - app.packageName
                                    else selected + app.packageName
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = chosen.isNotEmpty() && !adding, onClick = {
                adding = true
                scope.launch {
                    val count = withContext(Dispatchers.IO) { AndroidGames.add(appContext, chosen) }
                    Toast.makeText(context, uiStr(R.string.android_games_added, count), Toast.LENGTH_SHORT).show()
                    adding = false
                    onDismiss()
                }
            }) {
                Text(
                    when {
                        adding -> uiStr(R.string.android_games_adding)
                        chosen.isEmpty() -> uiStr(R.string.game_save_add_folder)
                        else -> uiStr(R.string.android_games_add_n, chosen.size)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !adding, onClick = onDismiss) { Text(uiStr(R.string.cancel)) }
        }
    )
}

@Composable
private fun AndroidAppRow(
    app: AndroidGames.InstalledApp,
    checked: Boolean,
    alreadyAdded: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { 40.dp.roundToPx() }
    // Off the main thread: an adaptive icon is rasterised on first use, then served from the cache.
    val icon by produceState<Bitmap?>(null, app.packageName) {
        value = withContext(Dispatchers.IO) { AndroidGames.iconBitmap(context.applicationContext, app.packageName, iconPx) }
    }
    val alpha = if (alreadyAdded) 0.45f else 1f
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onToggle),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).alpha(alpha),
                contentAlignment = Alignment.Center
            ) {
                val bmp = icon
                if (bmp != null) {
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(app.label.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f).alpha(alpha)) {
                Text(
                    app.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    if (alreadyAdded) uiStr(R.string.android_games_already_added) else app.packageName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Checkbox(checked = checked, onCheckedChange = { onToggle() }, enabled = enabled)
        }
    }
}
