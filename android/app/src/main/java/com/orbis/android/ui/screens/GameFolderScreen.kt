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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbis.android.R
import com.orbis.android.nativebridge.GameFolderDto
import com.orbis.android.ui.components.AppleActionRow
import com.orbis.android.ui.components.AppleGroupedCard
import com.orbis.android.ui.components.AppleHairlineDivider
import com.orbis.android.ui.components.ApplePrimaryButton
import com.orbis.android.ui.components.AppleSectionHeader
import com.orbis.android.ui.components.AppleSegmentedControl
import com.orbis.android.ui.components.AppleTintedButton
import com.orbis.android.ui.components.MetadataRow
import com.orbis.android.ui.components.PathPickerRow
import com.orbis.android.ui.theme.AppleColors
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
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                GameStatusSection(
                    folder = folder,
                    onChangeFolder = onPickGameFolder,
                    onRefresh = onRefresh,
                    onVerifyExportDir = onVerifyExportDir
                )
                if (!folder.isExport) {
                    RollbackSection(folder = folder, onRollback = onRollback)
                }
                Spacer(Modifier.height(16.dp))
            }
            if (!folder.isExport) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    UpdateInstallerSection(
                        state = state,
                        onPickUpdatePkg = onPickUpdatePkg,
                        onMergeModeChange = onMergeModeChange,
                        onCheckUpdate = onCheckUpdate,
                        onInstallUpdate = onInstallUpdate
                    )
                    ExportMergedSection(
                        state = state,
                        onPickExportDir = onPickExportDir,
                        onResumeExportChange = onResumeExportChange,
                        onExportMerged = onExportMerged
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            GameStatusSection(
                folder = folder,
                onChangeFolder = onPickGameFolder,
                onRefresh = onRefresh,
                onVerifyExportDir = onVerifyExportDir
            )
            if (!folder.isExport) {
                UpdateInstallerSection(
                    state = state,
                    onPickUpdatePkg = onPickUpdatePkg,
                    onMergeModeChange = onMergeModeChange,
                    onCheckUpdate = onCheckUpdate,
                    onInstallUpdate = onInstallUpdate
                )
                RollbackSection(folder = folder, onRollback = onRollback)
                ExportMergedSection(
                    state = state,
                    onPickExportDir = onPickExportDir,
                    onResumeExportChange = onResumeExportChange,
                    onExportMerged = onExportMerged
                )
            }
            Spacer(Modifier.height(20.dp))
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
        AppleGroupedCard(modifier = Modifier.widthIn(max = 520.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 38.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(AppleColors.Indigo, AppleColors.Purple)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderSpecial,
                        contentDescription = null,
                        tint = Color.White,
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
                Spacer(Modifier.height(6.dp))
                ApplePrimaryButton(
                    text = stringResource(R.string.open_game_folder),
                    icon = Icons.Rounded.FolderSpecial,
                    onClick = onPickGameFolder
                )
            }
        }
    }
}

@Composable
private fun GameStatusSection(
    folder: GameFolderDto,
    onChangeFolder: () -> Unit,
    onRefresh: () -> Unit,
    onVerifyExportDir: () -> Unit
) {
    AppleGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        AppleHairlineDivider()

        if (folder.isExport) {
            val summary = folder.exportSummary
            MetadataRow("Manifest", if (summary?.complete == true) "Complete" else "Incomplete", showDivider = false)
            summary?.error?.let { err ->
                Text(
                    err,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppleColors.Red,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ApplePrimaryButton(
                    text = stringResource(R.string.verify_export_dir),
                    icon = Icons.Rounded.Verified,
                    onClick = onVerifyExportDir
                )
                AppleTintedButton(
                    text = stringResource(R.string.change_folder),
                    onClick = onChangeFolder
                )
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
                MetadataRow(stringResource(R.string.install_mode), st.mode, showDivider = false)
                if (st.issues.isNotEmpty()) {
                    AppleHairlineDivider()
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        st.issues.forEach { issue ->
                            Text("• $issue", style = MaterialTheme.typography.bodySmall, color = AppleColors.Red)
                        }
                    }
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                AppleTintedButton(
                    text = stringResource(R.string.change_folder),
                    onClick = onChangeFolder
                )
            }
        }
    }
}

@Composable
private fun UpdateInstallerSection(
    state: OrbisUiState,
    onPickUpdatePkg: () -> Unit,
    onMergeModeChange: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit
) {
    Column {
        AppleSectionHeader(stringResource(R.string.install_update_section))
        AppleGroupedCard {
            PathPickerRow(
                label = stringResource(R.string.select_update_pkg),
                path = state.updatePkgPath,
                iconColor = AppleColors.Indigo,
                onPickClick = onPickUpdatePkg
            )
            AppleHairlineDivider(insetStart = true)
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppleSegmentedControl(
                    options = listOf(
                        stringResource(R.string.mode_separate),
                        stringResource(R.string.mode_merge)
                    ),
                    selectedIndex = if (state.updateMergeMode) 1 else 0,
                    onSelect = { onMergeModeChange(it == 1) }
                )
                AppleTintedButton(
                    text = stringResource(R.string.check_update),
                    enabled = state.updatePkgPath.isNotBlank(),
                    onClick = onCheckUpdate
                )
            }

            state.updatePlan?.let { plan ->
                AppleHairlineDivider()
                MetadataRow("Version", "${plan.currentVersion} → ${plan.updateVersion}", monospace = true)
                MetadataRow(stringResource(R.string.files_changed), plan.files.size.toString(), monospace = true)
                MetadataRow(stringResource(R.string.required_space), formatBytes(plan.requiredFreeBytes), monospace = true)
                MetadataRow(
                    stringResource(R.string.available_space),
                    formatBytes(plan.availableBytes),
                    monospace = true,
                    showDivider = false
                )
                Column(modifier = Modifier.padding(16.dp)) {
                    ApplePrimaryButton(
                        text = stringResource(R.string.install_update),
                        icon = Icons.Rounded.SystemUpdateAlt,
                        onClick = onInstallUpdate
                    )
                }
            }
        }
    }
}

@Composable
private fun RollbackSection(
    folder: GameFolderDto,
    onRollback: (String) -> Unit
) {
    val st = folder.status ?: return
    val hasSeparate = folder.canRollbackSeparate
    val hasMergedRestore = st.mode == "merge" && st.rollback != "none"
    val needsRecovery = st.pendingRecovery
    if (!hasSeparate && !hasMergedRestore && !needsRecovery) return

    Column {
        AppleSectionHeader(stringResource(R.string.rollback_section))
        AppleGroupedCard {
            var needsDivider = false
            if (hasSeparate) {
                AppleActionRow(
                    icon = Icons.Rounded.History,
                    iconColor = AppleColors.Orange,
                    title = stringResource(R.string.rollback_separate, folder.rollbackTargetVersion ?: st.baseVersion),
                    onClick = { onRollback("separate") }
                )
                needsDivider = true
            }
            if (hasMergedRestore) {
                if (needsDivider) AppleHairlineDivider(insetStart = true)
                AppleActionRow(
                    icon = Icons.Rounded.History,
                    iconColor = AppleColors.Orange,
                    title = stringResource(R.string.restore_base),
                    onClick = { onRollback("restore_merged") }
                )
                needsDivider = true
            }
            if (needsRecovery) {
                if (needsDivider) AppleHairlineDivider(insetStart = true)
                AppleActionRow(
                    icon = Icons.Rounded.History,
                    iconColor = AppleColors.Red,
                    title = stringResource(R.string.recover_merge),
                    onClick = { onRollback("recover") }
                )
            }
        }
    }
}

@Composable
private fun ExportMergedSection(
    state: OrbisUiState,
    onPickExportDir: () -> Unit,
    onResumeExportChange: (Boolean) -> Unit,
    onExportMerged: () -> Unit
) {
    Column {
        AppleSectionHeader(stringResource(R.string.export_section))
        AppleGroupedCard {
            PathPickerRow(
                label = stringResource(R.string.destination_folder),
                path = state.exportOutputDir,
                iconColor = AppleColors.Green,
                onPickClick = onPickExportDir
            )
            AppleHairlineDivider(insetStart = true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.resume_export),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.resumeExport,
                    onCheckedChange = onResumeExportChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = AppleColors.Green)
                )
            }
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) {
                ApplePrimaryButton(
                    text = stringResource(R.string.export_and_verify),
                    icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                    onClick = onExportMerged
                )
            }
        }
    }
}
