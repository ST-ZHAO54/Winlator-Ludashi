package com.zhao.pocketdeck.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.container.Shortcut
import com.zhao.pocketdeck.core.FileUtils
import com.zhao.pocketdeck.core.GameSaveManager
import com.zhao.pocketdeck.ui.uiStr
import java.io.File

@Composable
internal fun GameSaveLocationsButton(
    shortcut: Shortcut,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onSaved: () -> Unit
) {
    var open by remember(shortcut.file.path) { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = modifier) {
        Text(uiStr(R.string.game_save_edit_locations))
    }
    if (open) {
        val context = LocalContext.current
        val folders = remember { mutableStateListOf<String>().apply { addAll(GameSaveManager.getSaveFolders(shortcut)) } }
        var typed by remember { mutableStateOf("") }
        var destination by remember { mutableStateOf(GameSaveManager.getBackupLocation(shortcut)) }
        var error by remember { mutableStateOf<String?>(null) }
        var browsing by remember { mutableStateOf(false) }

        fun addFolder(path: String) {
            val value = path.trim()
            if (value.isEmpty()) return
            if (folders.none { it.equals(value, ignoreCase = true) }) folders.add(value)
            error = null
        }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                val path = FileUtils.getFilePathFromUri(context, uri)
                if (path.isNullOrBlank()) error = uiStr(R.string.steam_folder_unavailable)
                else {
                    destination = path
                    error = null
                }
            }
        }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(uiStr(R.string.game_save_edit_locations)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(uiStr(R.string.game_save_folders), style = MaterialTheme.typography.labelLarge)
                    Text(uiStr(R.string.game_save_folders_hint), style = MaterialTheme.typography.bodySmall)
                    if (folders.isEmpty()) {
                        Text(
                            uiStr(R.string.game_save_automatic),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    folders.toList().forEach { folder ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                folder,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 8.dp)
                            )
                            IconButton(onClick = { folders.remove(folder); error = null }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = uiStr(R.string.game_save_remove_folder))
                            }
                        }
                    }
                    OutlinedButton(onClick = { browsing = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(uiStr(R.string.game_save_browse), modifier = Modifier.padding(start = 8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = typed,
                            onValueChange = { typed = it; error = null },
                            label = { Text(uiStr(R.string.game_save_source_folder)) },
                            placeholder = { Text("D:\\Games\\Game\\Save") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { addFolder(typed); typed = "" }, enabled = typed.isNotBlank()) {
                            Text(uiStr(R.string.game_save_add_folder))
                        }
                    }
                    Text(uiStr(R.string.ui_backup_folder), style = MaterialTheme.typography.labelLarge)
                    Text(destination.ifEmpty { "Winlator/Saves" }, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { picker.launch(null) }) {
                        Text(uiStr(R.string.game_save_choose_backup_folder))
                    }
                    if (destination.isNotEmpty()) TextButton(onClick = { destination = ""; error = null }) {
                        Text(uiStr(R.string.game_save_use_default_backup_folder))
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // A path still in the text field counts as added.
                    if (typed.isNotBlank()) { addFolder(typed); typed = "" }
                    runCatching { GameSaveManager.setLocations(shortcut, folders.toList(), destination) }
                        .onSuccess { open = false; onSaved() }
                        .onFailure { error = it.message ?: uiStr(R.string.steam_folder_unavailable) }
                }) { Text(uiStr(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(uiStr(R.string.cancel)) } }
        )
        if (browsing) {
            WineFolderBrowser(
                shortcut = shortcut,
                onDismiss = { browsing = false },
                onChoose = { addFolder(it); browsing = false }
            )
        }
    }
}

/** Picks a folder on one of the container's Wine drives and hands back its Windows path ("D:\\Games\\Foo"). */
@Composable
private fun WineFolderBrowser(shortcut: Shortcut, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    val drives = remember { GameSaveManager.availableDrives(shortcut) }
    var drive by remember { mutableStateOf(drives.firstOrNull() ?: 'C') }
    val segments = remember { mutableStateListOf<String>() }
    val root = remember(drive) { GameSaveManager.driveDirectory(shortcut, drive) }
    val current = root?.let { segments.fold(it) { dir, name -> File(dir, name) } }
    val children = remember(drive, segments.toList()) {
        current?.listFiles()?.filter { it.isDirectory }?.map { it.name }
            ?.sortedWith(String.CASE_INSENSITIVE_ORDER).orEmpty()
    }
    val windowsPath = "$drive:\\" + segments.joinToString("\\")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(uiStr(R.string.game_save_browse)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (drives.isEmpty()) {
                    Text(uiStr(R.string.game_save_drive_missing), color = MaterialTheme.colorScheme.error)
                } else LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(drives) { letter ->
                        FilterChip(
                            selected = letter == drive,
                            onClick = { drive = letter; segments.clear() },
                            label = { Text("$letter:") }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { segments.removeAt(segments.lastIndex) }, enabled = segments.isNotEmpty()) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = uiStr(R.string.ui_up_directory))
                    }
                    Text(
                        windowsPath,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (children.isEmpty()) {
                    Text(
                        uiStr(R.string.game_save_no_subfolders),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(children) { name ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { segments.add(name) }
                                .padding(vertical = 10.dp)
                        ) {
                            Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onChoose(windowsPath) }, enabled = segments.isNotEmpty()) {
                Text(uiStr(R.string.game_save_use_this_folder))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(uiStr(R.string.cancel)) } }
    )
}
