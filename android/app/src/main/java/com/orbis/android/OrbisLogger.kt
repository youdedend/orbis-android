package com.orbis.android

import android.content.Context
import android.os.Build
import android.os.Environment
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Built-in diagnostic and crash logger.
 * Writes timestamped entries to app-private storage and mirrors them to
 * `/storage/emulated/0/Download/OrbisLogs/orbis.log` when storage access is granted.
 */
object OrbisLogger {
    private val lock = Any()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    @Volatile
    private var appLogFile: File? = null

    fun init(context: Context) {
        val dir = context.filesDir
        appLogFile = File(dir, "orbis.log")
        info(
            "APP",
            "Started Orbis v${BuildConfig.VERSION_NAME} | Device=${Build.MANUFACTURER} ${Build.MODEL} | SDK=${Build.VERSION.SDK_INT} | ABI=${Build.SUPPORTED_ABIS.firstOrNull()}"
        )

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            error("CRASH", "Uncaught exception on thread ${thread.name}:\n$sw")
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun info(tag: String, message: String) = append("INFO", tag, message)

    fun error(tag: String, message: String) = append("ERROR", tag, message)

    private fun append(level: String, tag: String, message: String) {
        val line = "${dateFormat.format(Date())} [$level/$tag] $message\n"
        synchronized(lock) {
            appLogFile?.let { file ->
                runCatching {
                    if (file.exists() && file.length() > 512 * 1024) {
                        val tail = file.readText().takeLast(256 * 1024)
                        file.writeText(tail)
                    }
                    file.appendText(line)
                }
            }
            mirrorToDownloads(line)
        }
    }

    private fun mirrorToDownloads(line: String) {
        runCatching {
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dir = File(downloads, "OrbisLogs")
            if (!dir.exists()) dir.mkdirs()
            val out = File(dir, "orbis.log")
            if (out.exists() && out.length() > 512 * 1024) {
                out.writeText(out.readText().takeLast(256 * 1024))
            }
            out.appendText(line)
        }
    }

    fun readLog(): String {
        synchronized(lock) {
            val file = appLogFile ?: return ""
            return runCatching {
                if (file.exists()) file.readText() else ""
            }.getOrDefault("")
        }
    }

    fun clearLog() {
        synchronized(lock) {
            appLogFile?.let { runCatching { it.writeText("") } }
            runCatching {
                val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val out = File(File(downloads, "OrbisLogs"), "orbis.log")
                if (out.exists()) out.writeText("")
            }
        }
    }

    fun publicLogPath(): String {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(File(downloads, "OrbisLogs"), "orbis.log").absolutePath
    }
}
