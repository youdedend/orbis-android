package com.orbis.android.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.orbis.android.OrbisLogger
import com.orbis.android.nativebridge.ContentsDto
import com.orbis.android.nativebridge.DirectoryReportDto
import com.orbis.android.nativebridge.ExtractResultDto
import com.orbis.android.nativebridge.GameFolderDto
import com.orbis.android.nativebridge.InstallPlanDto
import com.orbis.android.nativebridge.NativeResult
import com.orbis.android.nativebridge.OrbisRepository
import com.orbis.android.nativebridge.PackageInfoDto
import com.orbis.android.nativebridge.VerificationReportDto
import com.orbis.android.service.OrbisOperationService
import com.orbis.android.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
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
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val defaultOutputDir: String = "",

    val packageInfo: PackageInfoDto? = null,
    val packageIcon: Bitmap? = null,
    val passcode: String = "",
    val extractParentDir: String = "",
    val extractFolderName: String = "",
    val resumeExtraction: Boolean = false,
    val contents: ContentsDto? = null,
    val showingContents: Boolean = false,
    val verificationReport: VerificationReportDto? = null,

    val gameFolder: GameFolderDto? = null,
    val updatePkgPath: String = "",
    val updatePasscode: String = "",
    val updateMergeMode: Boolean = false,
    val updatePlan: InstallPlanDto? = null,
    val exportOutputDir: String = "",
    val resumeExport: Boolean = true,
    val directoryReport: DirectoryReportDto? = null,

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
        OrbisLogger.info("OP", "User requested cancel for opId=$opId")
        repo.cancel(opId)
    }

    fun openPackage(pkgPath: String, passcodeOverride: String? = null) {
        val code = (passcodeOverride ?: _uiState.value.passcode).takeIf { it.isNotBlank() }
        OrbisLogger.info("PKG", "Inspecting PKG: $pkgPath")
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
                    OrbisLogger.info("PKG", "Opened ${res.data.titleId} (${res.data.title}), size=${res.data.size}")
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
                    OrbisLogger.error("PKG", "Failed to inspect $pkgPath: ${res.message}")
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

        OrbisLogger.info("EXTRACT", "Start full extract: ${pkg.path} -> $outputPath (resume=${state.resumeExtraction})")
        runTrackedOperation("Extracting ${pkg.title}") { opId ->
            when (val res = repo.extractPkg(opId, pkg.path, outputPath, code, state.resumeExtraction)) {
                is NativeResult.Success -> showExtractResult(res.data)
                is NativeResult.Error -> showError("Extraction failed", res)
            }
        }
    }

    fun browsePackageContents() {
        val state = _uiState.value
        val pkg = state.packageInfo ?: return
        val code = state.passcode.takeIf { it.isNotBlank() }

        runTrackedOperation("Reading contents of ${pkg.title}") { opId ->
            when (val res = repo.listContents(opId, pkg.path, code)) {
                is NativeResult.Success -> {
                    OrbisLogger.info("BROWSE", "Listed ${res.data.items.size} items in ${pkg.titleId}")
                    _uiState.update { it.copy(contents = res.data, showingContents = true) }
                }
                is NativeResult.Error -> showError("Could not list contents", res)
            }
        }
    }

    fun extractSelectedPaths(paths: List<String>, scope: String, destinationDir: String) {
        val state = _uiState.value
        val pkg = state.packageInfo ?: return
        val code = state.passcode.takeIf { it.isNotBlank() }

        OrbisLogger.info("EXTRACT", "Start selective extract (${paths.size} paths, scope=$scope) -> $destinationDir")
        runTrackedOperation("Extracting ${paths.size} selected item(s)") { opId ->
            when (val res = repo.extractSelected(opId, pkg.path, destinationDir, code, scope, paths)) {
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

        OrbisLogger.info("VERIFY", "Start verify (metadataOnly=$metadataOnly): ${pkg.path}")
        runTrackedOperation(label) { opId ->
            when (val res = repo.verifyPkg(opId, pkg.path, code, metadataOnly)) {
                is NativeResult.Success -> {
                    OrbisLogger.info("VERIFY", "Result=${res.data.status}, digests=${res.data.digests}, macs=${res.data.macs}, failed=${res.data.failed}")
                    _uiState.update { it.copy(verificationReport = res.data) }
                }
                is NativeResult.Error -> showError("Verification failed", res)
            }
        }
    }

    fun openGameFolder(folderPath: String) {
        OrbisLogger.info("GAME", "Inspecting folder: $folderPath")
        runTrackedOperation("Inspecting game folder") { opId ->
            when (val res = repo.inspectGameFolder(opId, folderPath)) {
                is NativeResult.Success -> {
                    _uiState.update { it.copy(gameFolder = res.data, updatePlan = null) }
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

        runTrackedOperation("Checking update compatibility") { opId ->
            when (val res = repo.previewUpdate(opId, updatePkg, base, code, state.updateMergeMode)) {
                is NativeResult.Success -> _uiState.update { it.copy(updatePlan = res.data) }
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

        OrbisLogger.info("UPDATE", "Installing $updatePkg -> $base (merge=${state.updateMergeMode})")
        runTrackedOperation("Installing update") { opId ->
            when (val res = repo.installUpdate(opId, updatePkg, base, code, state.updateMergeMode)) {
                is NativeResult.Success -> {
                    val plan = res.data
                    OrbisLogger.info("UPDATE", "Installed ${plan.updateVersion} (${plan.files.size} changes)")
                    _uiState.update {
                        it.copy(
                            updatePlan = null,
                            resultDialog = ResultDialogState(
                                title = "Update installed (${plan.updateVersion})",
                                message = "Installed ${plan.files.size} file changes to:\n${plan.destination}"
                            )
                        )
                    }
                    val refreshed = repo.inspectGameFolder(repo.allocateOpId(), base)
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
        OrbisLogger.info("ROLLBACK", "Mode=$mode on $base")
        runTrackedOperation("Updating game folder") { opId ->
            when (val res = repo.rollbackGame(opId, base, mode)) {
                is NativeResult.Success -> {
                    _uiState.update { it.copy(resultDialog = ResultDialogState(res.data.title, res.data.message)) }
                    val refreshed = repo.inspectGameFolder(repo.allocateOpId(), base)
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

        OrbisLogger.info("EXPORT", "Exporting $base -> $outDir (resume=${state.resumeExport})")
        runTrackedOperation("Exporting merged game") { opId ->
            when (val res = repo.exportGame(opId, base, outDir, state.resumeExport)) {
                is NativeResult.Success -> _uiState.update { it.copy(directoryReport = res.data.verification) }
                is NativeResult.Error -> showError("Export failed", res)
            }
        }
    }

    fun verifyExportedFolder() {
        val dir = _uiState.value.gameFolder?.path ?: return
        runTrackedOperation("Verifying exported files") { opId ->
            when (val res = repo.verifyExportDir(opId, dir)) {
                is NativeResult.Success -> _uiState.update { it.copy(directoryReport = res.data) }
                is NativeResult.Error -> showError("Verification failed", res)
            }
        }
    }

    private fun showExtractResult(report: ExtractResultDto) {
        OrbisLogger.info("EXTRACT", "Finished: files=${report.files}, bytes=${report.bytes}, skipped=${report.skippedCount}, out=${report.outputDir}")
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
            it.copy(resultDialog = ResultDialogState(title, msg, isError = report.incomplete))
        }
        if (report.isBaseGame) {
            viewModelScope.launch {
                val res = repo.inspectGameFolder(repo.allocateOpId(), report.outputDir)
                if (res is NativeResult.Success) {
                    _uiState.update { it.copy(gameFolder = res.data) }
                }
            }
        }
    }

    private fun showError(title: String, err: NativeResult.Error) {
        OrbisLogger.error("OP", "$title (cancelled=${err.cancelled}): ${err.message}")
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
        block: suspend (opId: Long) -> Unit
    ) {
        if (_uiState.value.activeOperation != null) return
        val opId = repo.allocateOpId()
        val app = getApplication<Application>()
        val startedAt = System.currentTimeMillis()

        _uiState.update {
            it.copy(activeOperation = OperationProgress(opId = opId, title = title))
        }
        runCatching { OrbisOperationService.start(app, opId, title) }
            .onFailure { OrbisLogger.error("SERVICE", "Failed to start foreground service: ${it.message}") }

        // Poll Rust atomic progress cleanly from Kotlin (zero JNI calls from Rayon worker threads!)
        val poller = viewModelScope.launch(Dispatchers.IO) {
            var lastNotifTime = 0L
            var lastLogTime = 0L
            val am = app.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            val memInfo = android.app.ActivityManager.MemoryInfo()
            while (isActive) {
                delay(150L)
                val snap = repo.pollProgress(opId) ?: continue
                val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                val speed = (snap.bytesDone * 1000L) / elapsedMs
                _uiState.update { state ->
                    if (state.activeOperation?.opId == opId) {
                        state.copy(
                            activeOperation = state.activeOperation.copy(
                                phase = snap.phase,
                                currentItem = snap.currentItem,
                                bytesDone = snap.bytesDone,
                                bytesTotal = snap.bytesTotal,
                                speedBytesPerSec = speed
                            )
                        )
                    } else state
                }
                val now = System.currentTimeMillis()
                if (now - lastNotifTime >= 600L) {
                    lastNotifTime = now
                    val subtitle = if (snap.bytesTotal > 0) {
                        "${snap.phase} • ${formatBytes(snap.bytesDone)} / ${formatBytes(snap.bytesTotal)}"
                    } else snap.phase
                    runCatching {
                        OrbisOperationService.update(app, title, subtitle, snap.bytesDone, snap.bytesTotal)
                    }
                }
                if (now - lastLogTime >= 10_000L) {
                    lastLogTime = now
                    val availRam = if (am != null) {
                        am.getMemoryInfo(memInfo)
                        formatBytes(memInfo.availMem)
                    } else "?"
                    OrbisLogger.info(
                        "PROGRESS",
                        "${snap.phase} | ${formatBytes(snap.bytesDone)} / ${formatBytes(snap.bytesTotal)} | ${formatBytes(speed)}/s | availRAM=$availRam | item=${snap.currentItem}"
                    )
                }
            }
        }

        viewModelScope.launch {
            try {
                block(opId)
            } finally {
                poller.cancel()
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
