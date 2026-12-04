package com.orbis.android.nativebridge

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

fun interface ProgressListener {
    fun onProgress(phase: String, currentItem: String, bytesDone: Long, bytesTotal: Long)
}

object OrbisNative {
    init {
        System.loadLibrary("orbis_android")
    }

    external fun nativeCancelOperation(opId: Long)

    external fun nativeInspectPkg(pkgPath: String, passcode: String?): String

    external fun nativeReadIcon(pkgPath: String, passcode: String?): ByteArray?

    external fun nativeListContents(
        opId: Long,
        pkgPath: String,
        passcode: String?,
        listener: ProgressListener?
    ): String

    external fun nativeExtractPkg(
        opId: Long,
        pkgPath: String,
        outputDir: String,
        passcode: String?,
        resume: Boolean,
        listener: ProgressListener?
    ): String

    external fun nativeExtractSelected(
        opId: Long,
        pkgPath: String,
        outputDir: String,
        passcode: String?,
        scope: String,
        pathsJson: String,
        listener: ProgressListener?
    ): String

    external fun nativeVerifyPkg(
        opId: Long,
        pkgPath: String,
        passcode: String?,
        metadataOnly: Boolean,
        listener: ProgressListener?
    ): String

    external fun nativeInspectGameFolder(
        opId: Long,
        folderPath: String,
        listener: ProgressListener?
    ): String

    external fun nativePreviewUpdate(
        opId: Long,
        updatePkgPath: String,
        baseDir: String,
        passcode: String?,
        merge: Boolean,
        listener: ProgressListener?
    ): String

    external fun nativeInstallUpdate(
        opId: Long,
        updatePkgPath: String,
        baseDir: String,
        passcode: String?,
        merge: Boolean,
        listener: ProgressListener?
    ): String

    external fun nativeRollbackGame(
        opId: Long,
        baseDir: String,
        mode: String,
        listener: ProgressListener?
    ): String

    external fun nativeExportGame(
        opId: Long,
        baseDir: String,
        outputDir: String,
        resume: Boolean,
        listener: ProgressListener?
    ): String

    external fun nativeVerifyExportDir(
        opId: Long,
        dirPath: String,
        listener: ProgressListener?
    ): String
}

@Serializable
data class NativeEnvelope<T>(
    val ok: Boolean,
    val cancelled: Boolean = false,
    val data: T? = null,
    val error: String? = null
)

@Serializable
data class PackageInfoDto(
    val path: String,
    val title: String,
    @SerialName("title_id") val titleId: String,
    val version: String? = null,
    @SerialName("package_version") val packageVersion: String? = null,
    @SerialName("required_system") val requiredSystem: String? = null,
    @SerialName("content_id") val contentId: String,
    val region: String? = null,
    @SerialName("metadata_entries") val metadataEntries: Int,
    val kind: String,
    val size: Long,
    @SerialName("can_unlock_details") val canUnlockDetails: Boolean = false,
    @SerialName("has_icon") val hasIcon: Boolean = false,
    @SerialName("is_update") val isUpdate: Boolean = false,
    @SerialName("update_readable") val updateReadable: Boolean = false,
    @SerialName("suggested_folder") val suggestedFolder: String = "extracted-game",
    val warnings: List<String> = emptyList()
)

@Serializable
data class ContentItemDto(
    val path: String,
    val bytes: Long? = null,
    @SerialName("is_dir") val isDir: Boolean,
    val scope: String
)

@Serializable
data class ContentsDto(
    val items: List<ContentItemDto>,
    val warning: String? = null
)

@Serializable
data class SkippedItemDto(
    val path: String,
    val reason: String
)

@Serializable
data class ExtractResultDto(
    val files: Int,
    val bytes: Long,
    @SerialName("skipped_count") val skippedCount: Int,
    val skipped: List<SkippedItemDto> = emptyList(),
    val incomplete: Boolean,
    @SerialName("output_dir") val outputDir: String,
    @SerialName("is_base_game") val isBaseGame: Boolean
)

@Serializable
data class VerificationReportDto(
    val status: String,
    @SerialName("metadata_only") val metadataOnly: Boolean,
    val digests: Int,
    val macs: Int,
    val unavailable: Int,
    val failed: Int,
    val files: Int,
    val bytes: Long,
    val skipped: List<SkippedItemDto> = emptyList(),
    @SerialName("unavailable_reasons") val unavailableReasons: Map<String, Int> = emptyMap(),
    val error: String? = null,
    @SerialName("started_at_unix_seconds") val startedAtUnixSeconds: Long = 0
)

@Serializable
data class InstallationStatusDto(
    val mode: String,
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("title_id") val titleId: String,
    @SerialName("base_version") val baseVersion: String,
    @SerialName("active_version") val activeVersion: String? = null,
    val rollback: String,
    @SerialName("rollback_version") val rollbackVersion: String? = null,
    @SerialName("pending_recovery") val pendingRecovery: Boolean = false,
    @SerialName("unmanaged_directories") val unmanagedDirectories: List<String> = emptyList(),
    @SerialName("modified_files") val modifiedFiles: List<String> = emptyList(),
    val issues: List<String> = emptyList(),
    @SerialName("base_integrity") val baseIntegrity: String = ""
)

@Serializable
data class ExportSummaryDto(
    @SerialName("title_id") val titleId: String,
    val complete: Boolean,
    val error: String? = null
)

@Serializable
data class GameFolderDto(
    val path: String,
    @SerialName("is_export") val isExport: Boolean,
    val status: InstallationStatusDto? = null,
    @SerialName("can_rollback_separate") val canRollbackSeparate: Boolean = false,
    @SerialName("rollback_target_version") val rollbackTargetVersion: String? = null,
    @SerialName("export_summary") val exportSummary: ExportSummaryDto? = null
)

@Serializable
data class FileChangeDto(
    val path: String,
    val change: String
)

@Serializable
data class InstallPlanDto(
    val mode: String,
    @SerialName("backup_bytes") val backupBytes: Long = 0,
    @SerialName("title_id") val titleId: String,
    @SerialName("content_id") val contentId: String,
    @SerialName("current_version") val currentVersion: String,
    @SerialName("update_version") val updateVersion: String,
    val destination: String,
    @SerialName("extracted_bytes") val extractedBytes: Long = 0,
    @SerialName("required_free_bytes") val requiredFreeBytes: Long = 0,
    @SerialName("available_bytes") val availableBytes: Long = 0,
    val files: List<FileChangeDto> = emptyList()
)

@Serializable
data class ActionMessageDto(
    val title: String,
    val message: String
)

@Serializable
data class DirectoryIssueDto(
    val path: String,
    val kind: String,
    val message: String? = null
)

@Serializable
data class DirectoryReportDto(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("title_id") val titleId: String,
    @SerialName("base_version") val baseVersion: String,
    @SerialName("update_version") val updateVersion: String? = null,
    val complete: Boolean,
    @SerialName("checked_files") val checkedFiles: Int,
    val issues: List<DirectoryIssueDto> = emptyList()
)

@Serializable
data class ExportReportDto(
    val destination: String = "",
    val files: Int = 0,
    val bytes: Long = 0
)

@Serializable
data class ExportResultDto(
    val report: ExportReportDto,
    val verification: DirectoryReportDto
)
