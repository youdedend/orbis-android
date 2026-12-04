package com.orbis.android.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.orbis.android.MainActivity
import com.orbis.android.OrbisApp
import com.orbis.android.R
import com.orbis.android.nativebridge.OrbisNative

/**
 * Keeps the process alive with a Foreground Service & partial WakeLock during
 * multi-gigabyte PS4 PKG extractions, verifications, updates, and exports.
 */
class OrbisOperationService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var currentOpId: Long = -1L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                currentOpId = intent.getLongExtra(EXTRA_OP_ID, -1L)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.operation_running)
                acquireWakeLock()
                val notification = buildNotification(title, "", 0, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }

            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.operation_running)
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: ""
                val done = intent.getLongExtra(EXTRA_BYTES_DONE, 0L)
                val total = intent.getLongExtra(EXTRA_BYTES_TOTAL, 0L)
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, buildNotification(title, subtitle, done, total))
            }

            ACTION_CANCEL -> {
                val opId = intent.getLongExtra(EXTRA_OP_ID, currentOpId)
                if (opId > 0) {
                    OrbisNative.nativeCancelOperation(opId)
                }
            }

            ACTION_STOP -> {
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Orbis::PkgOperation")?.apply {
            acquire(60 * 60 * 1000L) // 1 hour max safety cap
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        bytesDone: Long,
        bytesTotal: Long
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val cancelIntent = Intent(this, OrbisOperationService::class.java).apply {
            action = ACTION_CANCEL
            putExtra(EXTRA_OP_ID, currentOpId)
        }
        val cancelPending = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, OrbisApp.CHANNEL_OPERATIONS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(subtitle.ifEmpty { getString(R.string.operation_running) })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.cancel),
                cancelPending
            )

        if (bytesTotal > 0) {
            val pct = ((bytesDone.toDouble() / bytesTotal.toDouble()) * 1000.0).toInt().coerceIn(0, 1000)
            builder.setProgress(1000, pct, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    companion object {
        private const val NOTIFICATION_ID = 4041
        private const val ACTION_START = "com.orbis.android.action.START"
        private const val ACTION_UPDATE = "com.orbis.android.action.UPDATE"
        private const val ACTION_CANCEL = "com.orbis.android.action.CANCEL"
        private const val ACTION_STOP = "com.orbis.android.action.STOP"

        private const val EXTRA_OP_ID = "op_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_BYTES_DONE = "bytes_done"
        private const val EXTRA_BYTES_TOTAL = "bytes_total"

        fun start(context: Context, opId: Long, title: String) {
            val intent = Intent(context, OrbisOperationService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_OP_ID, opId)
                putExtra(EXTRA_TITLE, title)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun update(context: Context, title: String, subtitle: String, done: Long, total: Long) {
            val intent = Intent(context, OrbisOperationService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_BYTES_DONE, done)
                putExtra(EXTRA_BYTES_TOTAL, total)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, OrbisOperationService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
