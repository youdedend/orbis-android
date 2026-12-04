package com.orbis.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbis.android.R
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
import com.orbis.android.viewmodel.OrbisViewModel

private enum class OrbisTab(val labelRes: Int, val icon: ImageVector) {
    PACKAGE(R.string.nav_package, Icons.Rounded.Archive),
    GAME_FOLDER(R.string.nav_game_folder, Icons.Rounded.FolderSpecial),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings)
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

@OptIn(ExperimentalMaterial3Api::class)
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

    val useNavRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (!useNavRail) {
                NavigationBar {
                    OrbisTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useNavRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    OrbisTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (!hasStoragePermission) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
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
    }

    // Built-in File & Folder Picker Dialog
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

    // Active Operation Progress Dialog
    state.activeOperation?.let { op ->
        OperationProgressDialog(
            progress = op,
            onCancel = viewModel::cancelActiveOperation
        )
    }

    // Verification Report Dialog
    state.verificationReport?.let { report ->
        VerificationReportDialog(
            report = report,
            onDismiss = viewModel::dismissVerificationReport
        )
    }

    // Export / Directory Verification Report Dialog
    state.directoryReport?.let { report ->
        DirectoryReportDialog(
            report = report,
            onDismiss = viewModel::dismissDirectoryReport
        )
    }

    // Result / Error Feedback Dialog
    state.resultDialog?.let { dlg ->
        ResultFeedbackDialog(
            state = dlg,
            onDismiss = viewModel::dismissResultDialog
        )
    }
}
