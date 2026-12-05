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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbis.android.R
import com.orbis.android.nativebridge.PackageInfoDto
import com.orbis.android.ui.components.AppleActionRow
import com.orbis.android.ui.components.AppleGroupedCard
import com.orbis.android.ui.components.AppleHairlineDivider
import com.orbis.android.ui.components.ApplePrimaryButton
import com.orbis.android.ui.components.AppleSectionHeader
import com.orbis.android.ui.components.AppleTintedButton
import com.orbis.android.ui.components.MetadataRow
import com.orbis.android.ui.components.PathPickerRow
import com.orbis.android.ui.theme.AppleColors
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
        // iPadOS-inspired two-pane layout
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
                PackageHeroCard(pkg = pkg, icon = state.packageIcon, onChangePkg = onPickPkg)
                PackageMetadataSection(pkg = pkg)
                if (pkg.canUnlockDetails || state.passcode.isNotEmpty()) {
                    PasscodeSection(
                        passcode = state.passcode,
                        onPasscodeChange = onPasscodeChange,
                        onUnlock = onUnlockWithPasscode
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                ExtractionSection(
                    state = state,
                    onPickDestination = onPickDestination,
                    onFolderNameChange = onFolderNameChange,
                    onResumeChange = onResumeChange,
                    onExtractClick = onExtractClick
                )
                InspectToolsSection(
                    onBrowseContentsClick = onBrowseContentsClick,
                    onVerifyFullClick = onVerifyFullClick,
                    onVerifyMetadataClick = onVerifyMetadataClick
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    } else {
        // iOS-inspired inset grouped single-column layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            PackageHeroCard(pkg = pkg, icon = state.packageIcon, onChangePkg = onPickPkg)
            ExtractionSection(
                state = state,
                onPickDestination = onPickDestination,
                onFolderNameChange = onFolderNameChange,
                onResumeChange = onResumeChange,
                onExtractClick = onExtractClick
            )
            InspectToolsSection(
                onBrowseContentsClick = onBrowseContentsClick,
                onVerifyFullClick = onVerifyFullClick,
                onVerifyMetadataClick = onVerifyMetadataClick
            )
            if (pkg.canUnlockDetails || state.passcode.isNotEmpty()) {
                PasscodeSection(
                    passcode = state.passcode,
                    onPasscodeChange = onPasscodeChange,
                    onUnlock = onUnlockWithPasscode
                )
            }
            PackageMetadataSection(pkg = pkg)
            Spacer(Modifier.height(20.dp))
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
                                listOf(AppleColors.Blue, AppleColors.Indigo)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = null,
                        tint = Color.White,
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
                Spacer(Modifier.height(6.dp))
                ApplePrimaryButton(
                    text = stringResource(R.string.open_pkg),
                    icon = Icons.Rounded.FolderZip,
                    onClick = onPickPkg
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PackageHeroCard(
    pkg: PackageInfoDto,
    icon: Bitmap?,
    onChangePkg: () -> Unit
) {
    AppleGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Apple App Store-style squircle artwork
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(AppleColors.Blue, AppleColors.Indigo)
                            )
                        ),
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
                            tint = Color.White,
                            modifier = Modifier.size(42.dp)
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
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ApplePillBadge(pkg.kind, AppleColors.Blue)
                        pkg.version?.let { ApplePillBadge("v$it", AppleColors.Green) }
                        pkg.requiredSystem?.let { ApplePillBadge("FW $it", AppleColors.Indigo) }
                        pkg.region?.let { ApplePillBadge(it, AppleColors.Orange) }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            AppleTintedButton(
                text = stringResource(R.string.change_pkg),
                icon = Icons.Rounded.FolderZip,
                onClick = onChangePkg
            )
        }
    }
}

@Composable
private fun ApplePillBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ExtractionSection(
    state: OrbisUiState,
    onPickDestination: () -> Unit,
    onFolderNameChange: (String) -> Unit,
    onResumeChange: (Boolean) -> Unit,
    onExtractClick: () -> Unit
) {
    Column {
        AppleSectionHeader(stringResource(R.string.extract_section))
        AppleGroupedCard {
            PathPickerRow(
                label = stringResource(R.string.destination_folder),
                path = state.extractParentDir,
                iconColor = AppleColors.Blue,
                onPickClick = onPickDestination
            )
            AppleHairlineDivider(insetStart = true)
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                OutlinedTextField(
                    value = state.extractFolderName,
                    onValueChange = onFolderNameChange,
                    label = { Text(stringResource(R.string.folder_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            AppleHairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.resume_extraction),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.resumeExtraction,
                    onCheckedChange = onResumeChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = AppleColors.Green)
                )
            }
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) {
                ApplePrimaryButton(
                    text = stringResource(R.string.extract_files),
                    icon = Icons.Rounded.Unarchive,
                    onClick = onExtractClick
                )
            }
        }
    }
}

@Composable
private fun InspectToolsSection(
    onBrowseContentsClick: () -> Unit,
    onVerifyFullClick: () -> Unit,
    onVerifyMetadataClick: () -> Unit
) {
    Column {
        AppleSectionHeader(stringResource(R.string.tools_section))
        AppleGroupedCard {
            AppleActionRow(
                icon = Icons.AutoMirrored.Rounded.ListAlt,
                iconColor = AppleColors.Indigo,
                title = stringResource(R.string.browse_contents),
                subtitle = stringResource(R.string.browse_contents_sub),
                onClick = onBrowseContentsClick
            )
            AppleHairlineDivider(insetStart = true)
            AppleActionRow(
                icon = Icons.Rounded.VerifiedUser,
                iconColor = AppleColors.Green,
                title = stringResource(R.string.verify_full),
                subtitle = stringResource(R.string.verify_full_sub),
                onClick = onVerifyFullClick
            )
            AppleHairlineDivider(insetStart = true)
            AppleActionRow(
                icon = Icons.Rounded.Shield,
                iconColor = AppleColors.Orange,
                title = stringResource(R.string.verify_metadata),
                subtitle = stringResource(R.string.verify_metadata_sub),
                onClick = onVerifyMetadataClick
            )
        }
    }
}

@Composable
private fun PasscodeSection(
    passcode: String,
    onPasscodeChange: (String) -> Unit,
    onUnlock: () -> Unit
) {
    Column {
        AppleSectionHeader(stringResource(R.string.passcode_label))
        AppleGroupedCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = passcode,
                    onValueChange = onPasscodeChange,
                    placeholder = { Text(stringResource(R.string.passcode_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                AppleTintedButton(
                    text = stringResource(R.string.passcode_unlock),
                    icon = Icons.Rounded.Key,
                    enabled = passcode.trim().length == 32,
                    tint = AppleColors.Orange,
                    onClick = onUnlock
                )
            }
        }
    }
}

@Composable
private fun PackageMetadataSection(pkg: PackageInfoDto) {
    Column {
        AppleSectionHeader(stringResource(R.string.pkg_details_section))
        AppleGroupedCard {
            MetadataRow(stringResource(R.string.title_id), pkg.titleId, monospace = true)
            MetadataRow(stringResource(R.string.content_id), pkg.contentId, monospace = true)
            pkg.version?.let { MetadataRow(stringResource(R.string.app_version), it, monospace = true) }
            pkg.packageVersion?.let { MetadataRow(stringResource(R.string.pkg_version), it, monospace = true) }
            pkg.requiredSystem?.let { MetadataRow(stringResource(R.string.required_fw), it, monospace = true) }
            pkg.region?.let { MetadataRow(stringResource(R.string.region), it) }
            MetadataRow(stringResource(R.string.size), formatBytes(pkg.size), monospace = true)
            MetadataRow(
                stringResource(R.string.entries),
                pkg.metadataEntries.toString(),
                monospace = true,
                showDivider = pkg.warnings.isNotEmpty()
            )
            if (pkg.warnings.isNotEmpty()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AppleColors.Orange,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.warnings),
                            style = MaterialTheme.typography.labelLarge,
                            color = AppleColors.Orange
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
    }
}
