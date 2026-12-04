package com.orbis.android.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.orbis.android.nativebridge.ContentsDto
import com.orbis.android.nativebridge.DirectoryReportDto
import com.orbis.android.nativebridge.ExtractResultDto
import com.orbis.android.nativebridge.GameFolderDto
import com.orbis.android.nativebridge.InstallPlanDto
import com.orbis.android.nativebridge.NativeResult
import com.orbis.android.nativebridge.OrbisRepository
import com.orbis.android.nativebridge.PackageInfoDto
import com.orbis.android.nativebridge.ProgressListener
import com.orbis.android.nativebridge.VerificationReportDto
import com.orbis.android.service.OrbisOperationService
import com.orbis.android.ui.theme.ThemePreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class OperationProgress(
    val opId: Long,
    val title: String,
    val phase: String = "",
    val currentItem: String = "",
    val bytesDone: Long = 0L,
    val bytesTotal: Long = 0L,
    val speedBytesPerSec: Long = 0L
)

data class ResultDialogState(
    val title: String,
    val message: String,
    val isError: Boolean = false
)

data class OrbisUiState(
    // Settings
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val defaultOutputDir: String = "",

    // Package tab
    val packageInfo: PackageInfoDto? = null,
    val packageIcon: Bitmap? = null,
    val passcode: String = "",
    val extractParentDir: String = "",
    val extractFolderName: String = "",
    val resumeExtraction: Boolean = false,
    val contents: ContentsDto? = null,
    val showingContents: Boolean = false,
    val verificationReport: VerificationReportDto? = null,

    // Game folder tab
    val gameFolder: GameFolderDto? = null,
    val updatePkgPath: String = "",
    val updatePasscode: String = "",
    val updateMergeMode: Boolean = false,
    val updatePlan: InstallPlanDto? = null,
    val exportOutputDir: String = "",
    val resumeExport: Boolean = true,
    val directoryReport: DirectoryReportDto? = null,

    // Global operation / feedback
    val activeOperation: OperationProgress? = null,
    val resultDialog: ResultDialogState? = null
)

class OrbisViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = OrbisRepository()
    private val prefs = application.getSharedPreferences("orbis_prefs", Context.MODE_PRIVATE)

    private val defaultGamesDir: String = run {
        val ext = Environment.getExternalStorageDirectory()
        File(ext, "Games").absolutePath
    }

    private val _uiState = MutableStateFlow(
        OrbisUiState(
            themePreference = ThemePreference.entries.getOrElse(
                prefs.getInt("theme", ThemePreference.SYSTEM.ordinal)
            ) { ThemePreference.SYSTEM },
            defaultOutputDir = prefs.getString("default_output_dir", defaultGamesDir) ?: defaultGamesDir,
            extractParentDir = prefs.getString("default_output_dir", defaultGamesDir) ?: defaultGamesDir,
            exportOutputDir = prefs.getString("default_output_dir", defaultGamesDir) ?: defaultGamesDir
        )
    )
    val uiState: StateFlow<OrbisUiState> = _uiState.asStateFlow()

    fun setThemePreference(pref: ThemePreference) {
        prefs.edit().putInt("theme", pref.ordinal).apply()
        _uiState.update { it.copy(themePreference = pref) }
    }

    fun setDefaultOutputDir(dir: String) {
        prefs.edit().putString("default_output_dir", dir).apply()
        _uiState.update {
            it.copy(
                defaultOutputDir = dir,
                extractParentDir = if (it.extractParentDir.isBlank()) dir else it.extractParentDir,
                exportOutputDir = if (it.exportOutputDir.isBlank()) dir else it.exportOutputDir
            )
        }
    }

    fun updatePasscode(value: String) = _uiState.update { it.copy(passcode = value) }
    fun updateExtractParentDir(dir: String) = _uiState.update { it.copy(extractParentDir = dir) }
    fun updateExtractFolderName(name: String) = _uiState.update { it.copy(extractFolderName = name) }
    fun updateResumeExtraction(resume: Boolean) = _uiState.update { it.copy(resumeExtraction = resume) }

    fun updateGameUpdatePkgPath(path: String) =
        _uiState.update { it.copy(updatePkgPath = path, updatePlan = null) }

    fun updateGameUpdatePasscode(code: String) =
        _uiState.update { it.copy(updatePasscode = code, updatePlan = null) }

    fun updateGameMergeMode(merge: Boolean) =
        _uiState.update { it.copy(updateMergeMode = merge, updatePlan = null) }

    fun updateExportOutputDir(dir: String) = _uiState.update { it.copy(exportOutputDir = dir) }
    fun updateResumeExport(resume: Boolean) = _uiState.update { it.copy(resumeExport = resume) }

    fun closeContents() = _uiState.update { it.copy(showingContents = false) }
    fun dismissVerificationReport() = _uiState.update { it.copy(verificationReport = null) }
    fun dismissDirectoryReport() = _uiState.update { it.copy(directoryReport = null) }
    fun dismissResultDialog() = _uiState.update { it.copy(resultDialog = null) }

    fun cancelActiveOperation() {
        val opId = _uiState.value.activeOperation?.opId ?: return
        repo.cancel(opId)
    }

    fun openPackage(pkgPath: String, passcodeOverride: String? = null) {
        val code = (passcodeOverride ?: _uiState.value.passcode).takeIf { it.isNotBlank() }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeOperation = OperationProgress(opId = -1L, title = "Reading package…"),
                    contents = null,
                    showingContents = false
                )
            }
            when (val res = repo.inspectPkg(pkgPath, code)) {
                is NativeResult.Success -> {
                    val icon = if (res.data.hasIcon) repo.readIcon(pkgPath, code) else null
                    _uiState.update {
                        it.copy(
                            packageInfo = res.data,
                            packageIcon = icon,
                            extractFolderName = res.data.suggestedFolder,
                            activeOperation = null
                        )
                    }
                }
                is NativeResult.Error -> {
                    _uiState.update {
                        it.copy(
                            activeOperation = null,
                            resultDialog = ResultDialogState("Cannot open PKG", res.message, isError = true)
                        )
                    }
                }
            }
        }
    }

    fun unlockCurrentPackage() {
        val pkg = _uiState.value.packageInfo ?: return
        openPackage(pkg.path, _uiState.value.passcode)
    }

    fun extractFullPackage() {
        val state = _uiState.value
        val pkg = state.packageInfo ?: return
        val folderName = state.extractFolderName.trim().ifEmpty { pkg.suggestedFolder }
        val outputPath = File(state.extractParentDir, folderName).absolutePath
        val code = state.passcode.takeIf { it.isNotBlank() }

        runTrackedOperation("Extracting ${pkg.title}") { opId, listener ->
            when (val res = repo.extractPkg(opId, pkg.path, outputPath, code, state.resumeExtraction, listener)) {
                is NativeResult.Success -> showExtractResult(res.data)
                is NativeResult.Error -> showError("Extraction failed", res)
            }
        }
    }

    fun browsePackageContents() {
        val state = _uiState.value
        val pkg = state.packageInfo ?: return
        val code = state.passcode.takeIf { it.isNotBlank() }

        runTrackedOperation("Reading contents of ${pkg.title}") { opId, listener ->
            when (val res = repo.listContents(opId, pkg.path, code, listener)) {
                is NativeResult.Success -> {
                    _uiState.update {
                        it.copy(contents = res.data, showingContents = true)
                    }
                }
                is NativeResult.Error -> showError("Could not list contents", res)
            }
        }
    }

    fun extractSelectedPaths(paths: List<String>, scope: String, destinationDir: String) {
        val state = _uiState.value
        val pkg = state.packageInfo ?: return
        val code = state.passcode.takeIf { it.isNotBlank() }

        runTrackedOperation("Extracting ${paths.size} selected item(s)") { opId, listener ->
            when (val res = repo.extractSelected(opId, pkg.path, destinationDir, code, scope, paths, listener)) {
                is NativeResult.Success -> showExtractResult(res.data)
                is NativeResult.Error -> showError("Extraction failed", res)
            }
        }
    }

    fun verifyPackage(metadataOnly: Boolean) {
        val state = _uiState.value
        val pkg = state.packageInfo ?: return
        val code = state.passcode.takeIf { it.isNotBlank() }
        val label = if (metadataOnly) "Verifying metadata" else "Verifying ${pkg.title}"

        runTrackedOperation(label) { opId, listener ->
            when (val res = repo.verifyPkg(opId, pkg.path, code, metadataOnly, listener)) {
                is NativeResult.Success -> {
                    _uiState.update { it.copy(verificationReport = res.data) }
                }
                is NativeResult.Error -> showError("Verification failed", res)
            }
        }
    }

    fun openGameFolder(folderPath: String) {
        runTrackedOperation("Inspecting game folder") { opId, listener ->
            when (val res = repo.inspectGameFolder(opId, folderPath, listener)) {
                is NativeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            gameFolder = res.data,
                            updatePlan = null
                        )
                    }
                }
                is NativeResult.Error -> showError("Cannot inspect folder", res)
            }
        }
    }

    fun refreshGameFolder() {
        val folder = _uiState.value.gameFolder?.path ?: return
        openGameFolder(folder)
    }

    fun checkUpdatePlan() {
        val state = _uiState.value
        val base = state.gameFolder?.path ?: return
        val updatePkg = state.updatePkgPath
        if (updatePkg.isBlank()) return
        val code = state.updatePasscode.takeIf { it.isNotBlank() }

        runTrackedOperation("Checking update compatibility") { opId, listener ->
            when (val res = repo.previewUpdate(opId, updatePkg, base, code, state.updateMergeMode, listener)) {
                is NativeResult.Success -> {
                    _uiState.update { it.copy(updatePlan = res.data) }
                }
                is NativeResult.Error -> showError("Update check failed", res)
            }
        }
    }

    fun installUpdate() {
        val state = _uiState.value
        val base = state.gameFolder?.path ?: return
        val updatePkg = state.updatePkgPath
        if (updatePkg.isBlank()) return
        val code = state.updatePasscode.takeIf { it.isNotBlank() }

        runTrackedOperation("Installing update") { opId, listener ->
            when (val res = repo.installUpdate(opId, updatePkg, base, code, state.updateMergeMode, listener)) {
                is NativeResult.Success -> {
                    val plan = res.data
                    _uiState.update {
                        it.copy(
                            updatePlan = null,
                            resultDialog = ResultDialogState(
                                title = "Update installed (${plan.updateVersion})",
                                message = "Installed ${plan.files.size} file changes to:\n${plan.destination}"
                            )
                        )
                    }
                    // Refresh status after install
                    val refreshOp = repo.allocateOpId()
                    val refreshed = repo.inspectGameFolder(refreshOp, base, null)
                    if (refreshed is NativeResult.Success) {
                        _uiState.update { it.copy(gameFolder = refreshed.data) }
                    }
                }
                is NativeResult.Error -> showError("Update installation failed", res)
            }
        }
    }

    fun rollbackGame(mode: String) {
        val base = _uiState.value.gameFolder?.path ?: return
        runTrackedOperation("Updating game folder") { opId, listener ->
            when (val res = repo.rollbackGame(opId, base, mode, listener)) {
                is NativeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            resultDialog = ResultDialogState(res.data.title, res.data.message)
                        )
                    }
                    val refreshOp = repo.allocateOpId()
                    val refreshed = repo.inspectGameFolder(refreshOp, base, null)
                    if (refreshed is NativeResult.Success) {
                        _uiState.update { it.copy(gameFolder = refreshed.data) }
                    }
                }
                is NativeResult.Error -> showError("Action failed", res)
            }
        }
    }

    fun exportMergedGame() {
        val state = _uiState.value
        val base = state.gameFolder?.path ?: return
        val titleId = state.gameFolder.status?.titleId ?: "merged-game"
        val outDir = File(state.exportOutputDir, "$titleId-MERGED").absolutePath

        runTrackedOperation("Exporting merged game") { opId, listener ->
            when (val res = repo.exportGame(opId, base, outDir, state.resumeExport, listener)) {
                is NativeResult.Success -> {
                    _uiState.update { it.copy(directoryReport = res.data.verification) }
                }
                is NativeResult.Error -> showError("Export failed", res)
            }
        }
    }

    fun verifyExportedFolder() {
        val dir = _uiState.value.gameFolder?.path ?: return
        runTrackedOperation("Verifying exported files") { opId, listener ->
            when (val res = repo.verifyExportDir(opId, dir, listener)) {
                is NativeResult.Success -> {
                    _uiState.update { it.copy(directoryReport = res.data) }
                }
                is NativeResult.Error -> showError("Verification failed", res)
            }
        }
    }

    private fun showExtractResult(report: ExtractResultDto) {
        val title = if (report.incomplete) "Extraction incomplete" else "Extraction complete"
        val msg = buildString {
            append("Files: ${report.files}\n")
            append("Size: ${formatBytes(report.bytes)}\n")
            append("Destination:\n${report.outputDir}")
            if (report.skippedCount > 0) {
                append("\n\nSkipped entries: ${report.skippedCount}")
            }
        }
        _uiState.update {
            it.copy(
                resultDialog = ResultDialogState(title, msg, isError = report.incomplete)
            )
        }
        if (report.isBaseGame) {
            // Also make it immediately available in Game Folder tab if user switches over
            viewModelScope.launch {
                val res = repo.inspectGameFolder(repo.allocateOpId(), report.outputDir, null)
                if (res is NativeResult.Success) {
                    _uiState.update { it.copy(gameFolder = res.data) }
                }
            }
        }
    }

    private fun showError(title: String, err: NativeResult.Error) {
        _uiState.update {
            it.copy(
                resultDialog = ResultDialogState(
                    title = if (err.cancelled) "Cancelled" else title,
                    message = err.message,
                    isError = !err.cancelled
                )
            )
        }
    }

    private fun runTrackedOperation(
        title: String,
        block: suspend (opId: Long, listener: ProgressListener) -> Unit
    ) {
        if (_uiState.value.activeOperation != null) return
        val opId = repo.allocateOpId()
        val app = getApplication<Application>()
        val startedAt = System.currentTimeMillis()
        var lastNotifTime = 0L

        _uiState.update {
            it.copy(activeOperation = OperationProgress(opId = opId, title = title))
        }
        runCatching { OrbisOperationService.start(app, opId, title) }

        val listener = ProgressListener { phase, currentItem, bytesDone, bytesTotal ->
            val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val speed = (bytesDone * 1000L) / elapsedMs
            _uiState.update { state ->
                if (state.activeOperation?.opId == opId) {
                    state.copy(
                        activeOperation = state.activeOperation.copy(
                            phase = phase,
                            currentItem = currentItem,
                            bytesDone = bytesDone,
                            bytesTotal = bytesTotal,
                            speedBytesPerSec = speed
                        )
                    )
                } else state
            }
            val now = System.currentTimeMillis()
            if (now - lastNotifTime >= 500L) {
                lastNotifTime = now
                val subtitle = if (bytesTotal > 0) {
                    "$phase • ${formatBytes(bytesDone)} / ${formatBytes(bytesTotal)}"
                } else phase
                runCatching { OrbisOperationService.update(app, title, subtitle, bytesDone, bytesTotal) }
            }
        }

        viewModelScope.launch {
            try {
                block(opId, listener)
            } finally {
                _uiState.update { it.copy(activeOperation = null) }
                runCatching { OrbisOperationService.stop(app) }
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = arrayOf("KiB", "MiB", "GiB", "TiB")
    var value = bytes.toDouble()
    var unitIdx = -1
    while (value >= 1024.0 && unitIdx < units.lastIndex) {
        value /= 1024.0
        unitIdx++
    }
    return String.format("%.1f %s", value, units[unitIdx])
}
