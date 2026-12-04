package com.orbis.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import com.orbis.android.R
import com.orbis.android.nativebridge.ContentsDto
import com.orbis.android.ui.components.AppleGroupedCard
import com.orbis.android.ui.components.AppleHairlineDivider
import com.orbis.android.ui.components.AppleSegmentedControl
import com.orbis.android.ui.theme.AppleColors
import com.orbis.android.viewmodel.formatBytes

@Composable
fun ContentsScreen(
    contents: ContentsDto,
    onBack: () -> Unit,
    onExtractSelected: (paths: List<String>, scope: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var scopeIndex by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf(setOf<String>()) }

    val scopes = listOf("all", "filesystem", "metadata")
    val scopeFilter = scopes[scopeIndex]

    val filtered = remember(contents.items, query, scopeFilter) {
        val q = query.trim().lowercase()
        contents.items.filter { item ->
            val scopeOk = scopeFilter == "all" || item.scope == scopeFilter
            val queryOk = q.isEmpty() || item.path.lowercase().contains(q)
            scopeOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "${stringResource(R.string.contents_title)} (${filtered.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            if (selected.isNotEmpty()) {
                TextButton(onClick = { selected = emptySet() }) {
                    Text(stringResource(R.string.clear_selection))
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_files)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))
        AppleSegmentedControl(
            options = listOf(
                stringResource(R.string.filter_all),
                stringResource(R.string.filter_pfs),
                stringResource(R.string.filter_metadata)
            ),
            selectedIndex = scopeIndex,
            onSelect = { scopeIndex = it }
        )

        contents.warning?.let { warn ->
            Spacer(Modifier.height(6.dp))
            Text(text = warn, style = MaterialTheme.typography.bodySmall, color = AppleColors.Orange)
        }

        Spacer(Modifier.height(10.dp))

        AppleGroupedCard(modifier = Modifier.weight(1f)) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filtered, key = { "${it.scope}:${it.path}" }) { item ->
                    val isChecked = selected.contains(item.path)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = if (isChecked) selected - item.path else selected + item.path
                            }
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + item.path else selected - item.path
                            }
                        )
                        Icon(
                            imageVector = if (item.isDir) {
                                Icons.Rounded.Folder
                            } else {
                                Icons.AutoMirrored.Rounded.InsertDriveFile
                            },
                            contentDescription = null,
                            tint = if (item.isDir) AppleColors.Blue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.path,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                append(item.scope)
                                item.bytes?.let { append(" • ${formatBytes(it)}") }
                            }
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AppleHairlineDivider(insetStart = true)
                }
            }
        }

        if (selected.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.selected_count, selected.size),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(
                        onClick = { onExtractSelected(selected.toList(), scopeFilter) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.extract_selected))
                    }
                }
            }
        }
    }
}
