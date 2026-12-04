package com.orbis.android.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbis.android.R
import com.orbis.android.nativebridge.PackageInfoDto
import com.orbis.android.ui.components.MetadataRow
import com.orbis.android.ui.components.PathPickerField
import com.orbis.android.ui.components.SectionCard
import com.orbis.android.viewmodel.OrbisUiState
import com.orbis.android.viewmodel.formatBytes

@Composable
fun PackageScreen(
    state: OrbisUiState,
    isExpanded: Boolean,
    onPickPkg: () -> Unit,
    onPickDestination: () -> Unit,
    onPasscodeChange: (String) -> Unit,
    onUnlockWithPasscode: () -> Unit,
    onFolderNameChange: (String) -> Unit,
    onResumeChange: (Boolean) -> Unit,
    onExtractClick: () -> Unit,
    onBrowseContentsClick: () -> Unit,
    onVerifyFullClick: () -> Unit,
    onVerifyMetadataClick: () -> Unit
) {
    val pkg = state.packageInfo
    if (pkg == null) {
        EmptyPackageHero(onPickPkg = onPickPkg)
        return
    }

    if (isExpanded) {
        // Tablet / Landscape two-pane layout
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
                PackageHeaderCard(pkg = pkg, icon = state.packageIcon, onChangePkg = onPickPkg)
                PackageMetadataCard(pkg = pkg)
                if (pkg.canUnlockDetails || state.passcode.isNotEmpty()) {
                    PasscodeCard(
                        passcode = state.passcode,
                        onPasscodeChange = onPasscodeChange,
                        onUnlock = onUnlockWithPasscode
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ExtractActionsCard(
                    state = state,
                    onPickDestination = onPickDestination,
                    onFolderNameChange = onFolderNameChange,
                    onResumeChange = onResumeChange,
                    onExtractClick = onExtractClick
                )
                InspectToolsCard(
                    onBrowseContentsClick = onBrowseContentsClick,
                    onVerifyFullClick = onVerifyFullClick,
                    onVerifyMetadataClick = onVerifyMetadataClick
                )
            }
        }
    } else {
        // Phone single-column layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PackageHeaderCard(pkg = pkg, icon = state.packageIcon, onChangePkg = onPickPkg)
            PackageMetadataCard(pkg = pkg)
            if (pkg.canUnlockDetails || state.passcode.isNotEmpty()) {
                PasscodeCard(
                    passcode = state.passcode,
                    onPasscodeChange = onPasscodeChange,
                    onUnlock = onUnlockWithPasscode
                )
            }
            ExtractActionsCard(
                state = state,
                onPickDestination = onPickDestination,
                onFolderNameChange = onFolderNameChange,
                onResumeChange = onResumeChange,
                onExtractClick = onExtractClick
            )
            InspectToolsCard(
                onBrowseContentsClick = onBrowseContentsClick,
                onVerifyFullClick = onVerifyFullClick,
                onVerifyMetadataClick = onVerifyMetadataClick
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EmptyPackageHero(onPickPkg: () -> Unit) {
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
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.no_pkg_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.no_pkg_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onPickPkg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.open_pkg))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PackageHeaderCard(
    pkg: PackageInfoDto,
    icon: Bitmap?,
    onChangePkg: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (icon != null) {
                        Image(
                            bitmap = icon.asImageBitmap(),
                            contentDescription = pkg.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Archive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pkg.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${pkg.titleId} • ${formatBytes(pkg.size)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AssistChip(onClick = {}, label = { Text(pkg.kind) })
                pkg.region?.let { AssistChip(onClick = {}, label = { Text(it) }) }
                pkg.version?.let { AssistChip(onClick = {}, label = { Text("v$it") }) }
                pkg.requiredSystem?.let { AssistChip(onClick = {}, label = { Text("FW $it") }) }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onChangePkg,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.change_pkg))
            }
        }
    }
}

@Composable
private fun PackageMetadataCard(pkg: PackageInfoDto) {
    SectionCard(title = "PARAM.SFO / PKG") {
        MetadataRow(stringResource(R.string.title_id), pkg.titleId, monospace = true)
        MetadataRow(stringResource(R.string.content_id), pkg.contentId, monospace = true)
        pkg.version?.let { MetadataRow(stringResource(R.string.app_version), it, monospace = true) }
        pkg.packageVersion?.let { MetadataRow(stringResource(R.string.pkg_version), it, monospace = true) }
        pkg.requiredSystem?.let { MetadataRow(stringResource(R.string.required_fw), it, monospace = true) }
        pkg.region?.let { MetadataRow(stringResource(R.string.region), it) }
        MetadataRow(stringResource(R.string.size), formatBytes(pkg.size), monospace = true)
        MetadataRow(stringResource(R.string.entries), pkg.metadataEntries.toString(), monospace = true)

        if (pkg.warnings.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.warnings),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(4.dp))
            pkg.warnings.forEach { warning ->
                Text(
                    text = "• $warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PasscodeCard(
    passcode: String,
    onPasscodeChange: (String) -> Unit,
    onUnlock: () -> Unit
) {
    SectionCard(title = stringResource(R.string.passcode_label), icon = Icons.Rounded.Key) {
        OutlinedTextField(
            value = passcode,
            onValueChange = onPasscodeChange,
            placeholder = { Text(stringResource(R.string.passcode_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onUnlock,
            enabled = passcode.trim().length == 32,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.passcode_unlock))
        }
    }
}

@Composable
private fun ExtractActionsCard(
    state: OrbisUiState,
    onPickDestination: () -> Unit,
    onFolderNameChange: (String) -> Unit,
    onResumeChange: (Boolean) -> Unit,
    onExtractClick: () -> Unit
) {
    SectionCard(title = stringResource(R.string.extract_section), icon = Icons.Rounded.Unarchive) {
        PathPickerField(
            label = stringResource(R.string.destination_folder),
            path = state.extractParentDir,
            onPickClick = onPickDestination
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.extractFolderName,
            onValueChange = onFolderNameChange,
            label = { Text(stringResource(R.string.folder_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.resume_extraction),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = state.resumeExtraction, onCheckedChange = onResumeChange)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onExtractClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Unarchive, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.extract_files))
        }
    }
}

@Composable
private fun InspectToolsCard(
    onBrowseContentsClick: () -> Unit,
    onVerifyFullClick: () -> Unit,
    onVerifyMetadataClick: () -> Unit
) {
    SectionCard(title = stringResource(R.string.verification_title), icon = Icons.Rounded.VerifiedUser) {
        FilledTonalButton(
            onClick = onBrowseContentsClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.ListAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.browse_contents))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onVerifyFullClick,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.verify_full), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onVerifyMetadataClick,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.verify_metadata), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
