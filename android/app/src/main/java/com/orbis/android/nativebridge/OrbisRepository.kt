package com.orbis.android.nativebridge

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicLong

sealed class NativeResult<out T> {
    data class Success<T>(val data: T) : NativeResult<T>()
    data class Error(val message: String, val cancelled: Boolean = false) : NativeResult<Nothing>()
}

class OrbisRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val nextOpId = AtomicLong(1L)

    fun allocateOpId(): Long = nextOpId.getAndIncrement()

    fun cancel(opId: Long) {
        if (opId > 0) {
            OrbisNative.nativeCancelOperation(opId)
        }
    }

    fun pollProgress(opId: Long): ProgressSnapshotDto? {
        if (opId <= 0) return null
        return runCatching {
            val raw = OrbisNative.nativePollProgress(opId)
            val env = json.decodeFromString<NativeEnvelope<ProgressSnapshotDto?>>(raw)
            if (env.ok) env.data else null
        }.getOrNull()
    }

    private inline fun <reified T> decode(raw: String): NativeResult<T> {
        return try {
            val env = json.decodeFromString<NativeEnvelope<T>>(raw)
            if (env.ok && env.data != null) {
                NativeResult.Success(env.data)
            } else {
                NativeResult.Error(env.error ?: "Unknown error", env.cancelled)
            }
        } catch (e: Exception) {
            NativeResult.Error("Failed to parse native response: ${e.message}")
        }
    }

    suspend fun inspectPkg(pkgPath: String, passcode: String?): NativeResult<PackageInfoDto> =
        withContext(Dispatchers.IO) {
            decode(OrbisNative.nativeInspectPkg(pkgPath, passcode))
        }

    suspend fun readIcon(pkgPath: String, passcode: String?): Bitmap? =
        withContext(Dispatchers.IO) {
            val bytes = OrbisNative.nativeReadIcon(pkgPath, passcode) ?: return@withContext null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }

    suspend fun listContents(
        opId: Long,
        pkgPath: String,
        passcode: String?
    ): NativeResult<ContentsDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeListContents(opId, pkgPath, passcode))
    }

    suspend fun extractPkg(
        opId: Long,
        pkgPath: String,
        outputDir: String,
        passcode: String?,
        resume: Boolean
    ): NativeResult<ExtractResultDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeExtractPkg(opId, pkgPath, outputDir, passcode, resume))
    }

    suspend fun extractSelected(
        opId: Long,
        pkgPath: String,
        outputDir: String,
        passcode: String?,
        scope: String,
        paths: List<String>
    ): NativeResult<ExtractResultDto> = withContext(Dispatchers.IO) {
        val pathsJson = json.encodeToString(paths)
        decode(
            OrbisNative.nativeExtractSelected(
                opId, pkgPath, outputDir, passcode, scope, pathsJson
            )
        )
    }

    suspend fun verifyPkg(
        opId: Long,
        pkgPath: String,
        passcode: String?,
        metadataOnly: Boolean
    ): NativeResult<VerificationReportDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeVerifyPkg(opId, pkgPath, passcode, metadataOnly))
    }

    suspend fun inspectGameFolder(
        opId: Long,
        folderPath: String
    ): NativeResult<GameFolderDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeInspectGameFolder(opId, folderPath))
    }

    suspend fun previewUpdate(
        opId: Long,
        updatePkgPath: String,
        baseDir: String,
        passcode: String?,
        merge: Boolean
    ): NativeResult<InstallPlanDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativePreviewUpdate(opId, updatePkgPath, baseDir, passcode, merge))
    }

    suspend fun installUpdate(
        opId: Long,
        updatePkgPath: String,
        baseDir: String,
        passcode: String?,
        merge: Boolean
    ): NativeResult<InstallPlanDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeInstallUpdate(opId, updatePkgPath, baseDir, passcode, merge))
    }

    suspend fun rollbackGame(
        opId: Long,
        baseDir: String,
        mode: String
    ): NativeResult<ActionMessageDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeRollbackGame(opId, baseDir, mode))
    }

    suspend fun exportGame(
        opId: Long,
        baseDir: String,
        outputDir: String,
        resume: Boolean
    ): NativeResult<ExportResultDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeExportGame(opId, baseDir, outputDir, resume))
    }

    suspend fun verifyExportDir(
        opId: Long,
        dirPath: String
    ): NativeResult<DirectoryReportDto> = withContext(Dispatchers.IO) {
        decode(OrbisNative.nativeVerifyExportDir(opId, dirPath))
    }
}
