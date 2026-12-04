package com.orbis.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbis.android.R
import com.orbis.android.nativebridge.GameFolderDto
import com.orbis.android.ui.components.MetadataRow
import com.orbis.android.ui.components.PathPickerField
import com.orbis.android.ui.components.SectionCard
import com.orbis.android.viewmodel.OrbisUiState
import com.orbis.android.viewmodel.formatBytes

@Composable
fun GameFolderScreen(
    state: OrbisUiState,
    isExpanded: Boolean,
    onPickGameFolder: () -> Unit,
    onRefresh: () -> Unit,
    onPickUpdatePkg: () -> Unit,
    onMergeModeChange: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onRollback: (String) -> Unit,
    onPickExportDir: () -> Unit,
    onResumeExportChange: (Boolean) -> Unit,
    onExportMerged: () -> Unit,
    onVerifyExportDir: () -> Unit
) {
    val folder = state.gameFolder
    if (folder == null) {
        EmptyGameFolderHero(onPickGameFolder = onPickGameFolder)
        return
    }

    if (isExpanded) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GameStatusCard(
                    folder = folder,
                    onChangeFolder = onPickGameFolder,
                    onRefresh = onRefresh,
                    onVerifyExportDir = onVerifyExportDir
                )
                if (!folder.isExport) {
                    RollbackCard(folder = folder, onRollback = onRollback)
                }
            }
            if (!folder.isExport) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    UpdateInstallerCard(
                        state = state,
                        onPickUpdatePkg = onPickUpdatePkg,
                        onMergeModeChange = onMergeModeChange,
                        onCheckUpdate = onCheckUpdate,
                        onInstallUpdate = onInstallUpdate
                    )
                    ExportMergedCard(
                        state = state,
                        onPickExportDir = onPickExportDir,
                        onResumeExportChange = onResumeExportChange,
                        onExportMerged = onExportMerged
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GameStatusCard(
                folder = folder,
                onChangeFolder = onPickGameFolder,
                onRefresh = onRefresh,
                onVerifyExportDir = onVerifyExportDir
            )
            if (!folder.isExport) {
                UpdateInstallerCard(
                    state = state,
                    onPickUpdatePkg = onPickUpdatePkg,
                    onMergeModeChange = onMergeModeChange,
                    onCheckUpdate = onCheckUpdate,
                    onInstallUpdate = onInstallUpdate
                )
                RollbackCard(folder = folder, onRollback = onRollback)
                ExportMergedCard(
                    state = state,
                    onPickExportDir = onPickExportDir,
                    onResumeExportChange = onResumeExportChange,
                    onExportMerged = onExportMerged
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EmptyGameFolderHero(onPickGameFolder: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.primary
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderSpecial,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.no_folder_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.no_folder_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onPickGameFolder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Rounded.FolderSpecial, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.open_game_folder))
                }
            }
        }
    }
}

@Composable
private fun GameStatusCard(
    folder: GameFolderDto,
    onChangeFolder: () -> Unit,
    onRefresh: () -> Unit,
    onVerifyExportDir: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (folder.isExport) {
                            folder.exportSummary?.titleId?.ifBlank { "Exported Game" } ?: "Exported Game"
                        } else {
                            folder.status?.titleId ?: "Game Folder"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = folder.path,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh))
                }
            }

            Spacer(Modifier.height(10.dp))
            if (folder.isExport) {
                val summary = folder.exportSummary
                MetadataRow("Manifest", if (summary?.complete == true) "Complete" else "Incomplete")
                summary?.error?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onVerifyExportDir,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Verified, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.verify_export_dir))
                }
            } else {
                folder.status?.let { st ->
                    MetadataRow(stringResource(R.string.title_id), st.titleId, monospace = true)
                    MetadataRow(stringResource(R.string.base_version), st.baseVersion, monospace = true)
                    MetadataRow(
                        stringResource(R.string.active_version),
                        st.activeVersion ?: st.baseVersion,
                        monospace = true
                    )
                    MetadataRow(stringResource(R.string.install_mode), st.mode)
                    if (st.issues.isNotEmpty()) {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        st.issues.forEach { issue ->
                            Text("• $issue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onChangeFolder,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.change_folder))
            }
        }
    }
}

@Composable
private fun UpdateInstallerCard(
    state: OrbisUiState,
    onPickUpdatePkg: () -> Unit,
    onMergeModeChange: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit
) {
    SectionCard(title = stringResource(R.string.install_update_section), icon = Icons.Rounded.SystemUpdateAlt) {
        PathPickerField(
            label = stringResource(R.string.select_update_pkg),
            path = state.updatePkgPath,
            onPickClick = onPickUpdatePkg
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !state.updateMergeMode,
                onClick = { onMergeModeChange(false) },
                label = { Text(stringResource(R.string.mode_separate)) }
            )
            FilterChip(
                selected = state.updateMergeMode,
                onClick = { onMergeModeChange(true) },
                label = { Text(stringResource(R.string.mode_merge)) }
            )
        }
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onCheckUpdate,
            enabled = state.updatePkgPath.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(R.string.check_update))
        }

        state.updatePlan?.let { plan ->
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            MetadataRow("Version", "${plan.currentVersion} → ${plan.updateVersion}", monospace = true)
            MetadataRow("Files changed", plan.files.size.toString(), monospace = true)
            MetadataRow("Required space", formatBytes(plan.requiredFreeBytes), monospace = true)
            MetadataRow("Available space", formatBytes(plan.availableBytes), monospace = true)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onInstallUpdate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.install_update))
            }
        }
    }
}

@Composable
private fun RollbackCard(
    folder: GameFolderDto,
    onRollback: (String) -> Unit
) {
    val st = folder.status ?: return
    val hasSeparate = folder.canRollbackSeparate
    val hasMergedRestore = st.mode == "merge" && st.rollback != "none"
    val needsRecovery = st.pendingRecovery

    if (!hasSeparate && !hasMergedRestore && !needsRecovery) return

    SectionCard(title = stringResource(R.string.rollback_section), icon = Icons.Rounded.History) {
        if (hasSeparate) {
            OutlinedButton(
                onClick = { onRollback("separate") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.rollback_separate, folder.rollbackTargetVersion ?: st.baseVersion))
            }
        }
        if (hasMergedRestore) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onRollback("restore_merged") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.restore_base))
            }
        }
        if (needsRecovery) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onRollback("recover") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.recover_merge))
            }
        }
    }
}

@Composable
private fun ExportMergedCard(
    state: OrbisUiState,
    onPickExportDir: () -> Unit,
    onResumeExportChange: (Boolean) -> Unit,
    onExportMerged: () -> Unit
) {
    SectionCard(title = stringResource(R.string.export_section), icon = Icons.Rounded.DriveFileMove) {
        PathPickerField(
            label = stringResource(R.string.destination_folder),
            path = state.exportOutputDir,
            onPickClick = onPickExportDir
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.resume_export),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = state.resumeExport, onCheckedChange = onResumeExportChange)
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onExportMerged,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.DriveFileMove, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.export_and_verify))
        }
    }
}
