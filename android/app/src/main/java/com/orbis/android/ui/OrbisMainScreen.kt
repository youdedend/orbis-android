package com.orbis.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbis.android.BuildConfig
import com.orbis.android.R
import com.orbis.android.ui.components.AppleSquircleIcon
import com.orbis.android.ui.components.BrowserMode
import com.orbis.android.ui.components.DirectoryReportDialog
import com.orbis.android.ui.components.FileBrowserDialog
import com.orbis.android.ui.components.OperationProgressDialog
import com.orbis.android.ui.components.ResultFeedbackDialog
import com.orbis.android.ui.components.StoragePermissionBanner
import com.orbis.android.ui.components.VerificationReportDialog
import com.orbis.android.ui.screens.ContentsScreen
import com.orbis.android.ui.screens.GameFolderScreen
import com.orbis.android.ui.screens.PackageScreen
import com.orbis.android.ui.screens.SettingsScreen
import com.orbis.android.ui.theme.AppleColors
import com.orbis.android.viewmodel.OrbisViewModel

private enum class OrbisTab(val labelRes: Int, val icon: ImageVector, val color: Color) {
    PACKAGE(R.string.nav_package, Icons.Rounded.Archive, AppleColors.Blue),
    GAME_FOLDER(R.string.nav_game_folder, Icons.Rounded.FolderSpecial, AppleColors.Indigo),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, AppleColors.Orange)
}

private enum class PickerRequest {
    OPEN_PKG,
    EXTRACT_DEST,
    SELECTED_EXTRACT_DEST,
    OPEN_GAME_FOLDER,
    PICK_UPDATE_PKG,
    EXPORT_DEST,
    DEFAULT_OUTPUT_DIR
}

@Composable
fun OrbisMainScreen(
    viewModel: OrbisViewModel,
    widthSizeClass: WindowWidthSizeClass,
    hasStoragePermission: Boolean,
    onRequestStoragePermission: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(OrbisTab.PACKAGE) }
    var activePicker by remember { mutableStateOf<PickerRequest?>(null) }
    var pendingSelectedPaths by remember { mutableStateOf<Pair<List<String>, String>?>(null) }

    val isTablet = widthSizeClass != WindowWidthSizeClass.Compact
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded

    val detailContent: @Composable (Modifier) -> Unit = { containerModifier ->
        Column(modifier = containerModifier) {
            // Apple iOS / iPadOS Large Title Header inside the detail pane
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = if (isTablet) 24.dp else 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (!isTablet && currentTab == OrbisTab.PACKAGE) {
                        stringResource(R.string.app_name)
                    } else {
                        stringResource(currentTab.labelRes)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (!hasStoragePermission) {
                Box(modifier = Modifier.padding(horizontal = if (isTablet) 24.dp else 16.dp, vertical = 6.dp)) {
                    StoragePermissionBanner(onGrantClick = onRequestStoragePermission)
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (currentTab) {
                    OrbisTab.PACKAGE -> {
                        val contents = state.contents
                        if (state.showingContents && contents != null) {
                            ContentsScreen(
                                contents = contents,
                                onBack = { viewModel.closeContents() },
                                onExtractSelected = { paths, scope ->
                                    pendingSelectedPaths = paths to scope
                                    activePicker = PickerRequest.SELECTED_EXTRACT_DEST
                                }
                            )
                        } else {
                            PackageScreen(
                                state = state,
                                isExpanded = isExpanded,
                                onPickPkg = { activePicker = PickerRequest.OPEN_PKG },
                                onPickDestination = { activePicker = PickerRequest.EXTRACT_DEST },
                                onPasscodeChange = viewModel::updatePasscode,
                                onUnlockWithPasscode = viewModel::unlockCurrentPackage,
                                onFolderNameChange = viewModel::updateExtractFolderName,
                                onResumeChange = viewModel::updateResumeExtraction,
                                onExtractClick = viewModel::extractFullPackage,
                                onBrowseContentsClick = viewModel::browsePackageContents,
                                onVerifyFullClick = { viewModel.verifyPackage(metadataOnly = false) },
                                onVerifyMetadataClick = { viewModel.verifyPackage(metadataOnly = true) }
                            )
                        }
                    }

                    OrbisTab.GAME_FOLDER -> {
                        GameFolderScreen(
                            state = state,
                            isExpanded = isExpanded,
                            onPickGameFolder = { activePicker = PickerRequest.OPEN_GAME_FOLDER },
                            onRefresh = viewModel::refreshGameFolder,
                            onPickUpdatePkg = { activePicker = PickerRequest.PICK_UPDATE_PKG },
                            onMergeModeChange = viewModel::updateGameMergeMode,
                            onCheckUpdate = viewModel::checkUpdatePlan,
                            onInstallUpdate = viewModel::installUpdate,
                            onRollback = viewModel::rollbackGame,
                            onPickExportDir = { activePicker = PickerRequest.EXPORT_DEST },
                            onResumeExportChange = viewModel::updateResumeExport,
                            onExportMerged = viewModel::exportMergedGame,
                            onVerifyExportDir = viewModel::verifyExportedFolder
                        )
                    }

                    OrbisTab.SETTINGS -> {
                        SettingsScreen(
                            state = state,
                            hasStoragePermission = hasStoragePermission,
                            onRequestStoragePermission = onRequestStoragePermission,
                            onThemeChange = viewModel::setThemePreference,
                            onPickDefaultOutputDir = { activePicker = PickerRequest.DEFAULT_OUTPUT_DIR }
                        )
                    }
                }
            }
        }
    }

    if (isTablet) {
        // Authentic iPadOS Full-Height Sidebar + Detail Split View
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                IpadSidebar(
                    currentTab = currentTab,
                    compactWidth = !isExpanded,
                    onSelectTab = { currentTab = it }
                )
                VerticalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                )
                detailContent(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .navigationBarsPadding()
                )
            }
        }
    } else {
        // Authentic iOS Bottom Tab Bar Layout
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                Column {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        OrbisTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            detailContent(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }

    activePicker?.let { req ->
        val mode = when (req) {
            PickerRequest.OPEN_PKG, PickerRequest.PICK_UPDATE_PKG -> BrowserMode.PICK_PKG_FILE
            else -> BrowserMode.PICK_FOLDER
        }
        val initial = when (req) {
            PickerRequest.EXTRACT_DEST -> state.extractParentDir
            PickerRequest.EXPORT_DEST -> state.exportOutputDir
            PickerRequest.DEFAULT_OUTPUT_DIR -> state.defaultOutputDir
            PickerRequest.OPEN_GAME_FOLDER -> state.gameFolder?.path ?: state.defaultOutputDir
            else -> null
        }
        FileBrowserDialog(
            mode = mode,
            initialPath = initial,
            onSelect = { selectedPath ->
                activePicker = null
                when (req) {
                    PickerRequest.OPEN_PKG -> viewModel.openPackage(selectedPath)
                    PickerRequest.EXTRACT_DEST -> viewModel.updateExtractParentDir(selectedPath)
                    PickerRequest.SELECTED_EXTRACT_DEST -> {
                        val pending = pendingSelectedPaths
                        pendingSelectedPaths = null
                        if (pending != null) {
                            viewModel.extractSelectedPaths(pending.first, pending.second, selectedPath)
                        }
                    }
                    PickerRequest.OPEN_GAME_FOLDER -> viewModel.openGameFolder(selectedPath)
                    PickerRequest.PICK_UPDATE_PKG -> viewModel.updateGameUpdatePkgPath(selectedPath)
                    PickerRequest.EXPORT_DEST -> viewModel.updateExportOutputDir(selectedPath)
                    PickerRequest.DEFAULT_OUTPUT_DIR -> viewModel.setDefaultOutputDir(selectedPath)
                }
            },
            onDismiss = {
                activePicker = null
                pendingSelectedPaths = null
            }
        )
    }

    state.activeOperation?.let { op ->
        OperationProgressDialog(
            progress = op,
            onCancel = viewModel::cancelActiveOperation
        )
    }

    state.verificationReport?.let { report ->
        VerificationReportDialog(
            report = report,
            onDismiss = viewModel::dismissVerificationReport
        )
    }

    state.directoryReport?.let { report ->
        DirectoryReportDialog(
            report = report,
            onDismiss = viewModel::dismissDirectoryReport
        )
    }

    state.resultDialog?.let { dlg ->
        ResultFeedbackDialog(
            state = dlg,
            onDismiss = viewModel::dismissResultDialog
        )
    }
}

@Composable
private fun IpadSidebar(
    currentTab: OrbisTab,
    compactWidth: Boolean,
    onSelectTab: (OrbisTab) -> Unit
) {
    Surface(
        modifier = Modifier
            .width(if (compactWidth) 200.dp else 250.dp)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            // App brand header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(listOf(AppleColors.Blue, AppleColors.Indigo))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // iPadOS Sidebar Navigation Items
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OrbisTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTab(tab) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppleSquircleIcon(
                                icon = tab.icon,
                                backgroundColor = if (selected) MaterialTheme.colorScheme.primary else tab.color
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
