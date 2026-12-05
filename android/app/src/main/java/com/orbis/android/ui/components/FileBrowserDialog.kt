package com.orbis.android.ui.components

import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbis.android.R
import com.orbis.android.viewmodel.formatBytes
import java.io.File

enum class BrowserMode {
    PICK_PKG_FILE,
    PICK_FOLDER
}

@Composable
fun FileBrowserDialog(
    mode: BrowserMode,
    initialPath: String? = null,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val rootDir = remember { Environment.getExternalStorageDirectory() }
    val startDir = remember(initialPath) {
        val candidate = initialPath?.let { File(it) }
        when {
            candidate != null && candidate.exists() && candidate.isDirectory -> candidate
            candidate != null && candidate.parentFile?.exists() == true -> candidate.parentFile!!
            else -> rootDir
        }
    }

    var currentDir by remember { mutableStateOf(startDir) }
    var refreshTick by remember { mutableStateOf(0) }
    var showNewFolderDialog by remember { mutableStateOf(false) }

    val entries = remember(currentDir, mode, refreshTick) {
        val children = currentDir.listFiles()?.toList().orEmpty()
        children
            .filter { file ->
                if (file.name.startsWith(".")) return@filter false
                when (mode) {
                    BrowserMode.PICK_FOLDER -> file.isDirectory
                    BrowserMode.PICK_PKG_FILE -> file.isDirectory || file.name.endsWith(".pkg", ignoreCase = true)
                }
            }
            .sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentDir.parentFile != null && currentDir.absolutePath != rootDir.absolutePath) {
                        IconButton(onClick = { currentDir = currentDir.parentFile ?: rootDir }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                    Text(
                        text = if (mode == BrowserMode.PICK_PKG_FILE) {
                            stringResource(R.string.browse_pkg_title)
                        } else {
                            stringResource(R.string.browse_folder_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (mode == BrowserMode.PICK_FOLDER) {
                        IconButton(onClick = { showNewFolderDialog = true }) {
                            Icon(
                                Icons.Rounded.CreateNewFolder,
                                contentDescription = stringResource(R.string.new_folder),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Quick shortcuts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shortcuts = listOf(
                        stringResource(R.string.shortcut_internal) to rootDir,
                        stringResource(R.string.shortcut_downloads) to File(rootDir, "Download"),
                        stringResource(R.string.shortcut_games) to File(rootDir, "Games")
                    )
                    shortcuts.forEach { (label, dir) ->
                        FilterChip(
                            selected = currentDir.absolutePath == dir.absolutePath,
                            onClick = {
                                if (!dir.exists() && label == shortcuts.last().first) {
                                    dir.mkdirs()
                                }
                                if (dir.exists()) currentDir = dir
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = currentDir.absolutePath,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()

                // File / Folder List
                if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.empty_folder),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(entries, key = { it.absolutePath }) { file ->
                            val isPkg = !file.isDirectory && file.name.endsWith(".pkg", ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (file.isDirectory) {
                                            currentDir = file
                                        } else if (mode == BrowserMode.PICK_PKG_FILE) {
                                            onSelect(file.absolutePath)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when {
                                        file.isDirectory -> Icons.Rounded.Folder
                                        isPkg -> Icons.Rounded.Archive
                                        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        file.isDirectory -> MaterialTheme.colorScheme.primary
                                        isPkg -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!file.isDirectory) {
                                        Text(
                                            text = formatBytes(file.length()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    if (mode == BrowserMode.PICK_FOLDER) {
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { onSelect(currentDir.absolutePath) }) {
                            Text(stringResource(R.string.use_this_folder))
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(stringResource(R.string.new_folder)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.folder_name_prompt)) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isNotEmpty() && !trimmed.contains('/')) {
                            val created = File(currentDir, trimmed)
                            if (created.mkdirs() || created.isDirectory) {
                                currentDir = created
                                refreshTick++
                            }
                        }
                        showNewFolderDialog = false
                    }
                ) {
                    Text(stringResource(R.string.create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
