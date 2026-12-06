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
 * Progress updates are pushed directly via NotificationManager (no repeated startService calls).
 */
class OrbisOperationService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                activeOpId = intent.getLongExtra(EXTRA_OP_ID, -1L)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.operation_running)
                acquireWakeLock()
                val notification = buildNotification(this, activeOpId, title, "", 0, 0)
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

            ACTION_CANCEL -> {
                val opId = intent.getLongExtra(EXTRA_OP_ID, activeOpId)
                if (opId > 0) {
                    OrbisNative.nativeCancelOperation(opId)
                }
            }

            ACTION_STOP -> {
                activeOpId = -1L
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
            acquire(60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    companion object {
        private const val NOTIFICATION_ID = 4041
        private const val ACTION_START = "com.orbis.android.action.START"
        private const val ACTION_CANCEL = "com.orbis.android.action.CANCEL"
        private const val ACTION_STOP = "com.orbis.android.action.STOP"

        private const val EXTRA_OP_ID = "op_id"
        private const val EXTRA_TITLE = "title"

        @Volatile
        private var activeOpId: Long = -1L

        private fun buildNotification(
            context: Context,
            opId: Long,
            title: String,
            subtitle: String,
            bytesDone: Long,
            bytesTotal: Long
        ): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val cancelIntent = Intent(context, OrbisOperationService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_OP_ID, opId)
            }
            val cancelPending = PendingIntent.getService(
                context,
                1,
                cancelIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val builder = NotificationCompat.Builder(context, OrbisApp.CHANNEL_OPERATIONS)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(subtitle.ifEmpty { context.getString(R.string.operation_running) })
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openPending)
                .addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    context.getString(R.string.cancel),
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

        fun start(context: Context, opId: Long, title: String) {
            activeOpId = opId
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
            val opId = activeOpId
            if (opId <= 0) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.notify(NOTIFICATION_ID, buildNotification(context, opId, title, subtitle, done, total))
        }

        fun stop(context: Context) {
            activeOpId = -1L
            val intent = Intent(context, OrbisOperationService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
