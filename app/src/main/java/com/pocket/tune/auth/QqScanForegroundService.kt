package com.pocket.tune.auth

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pocket.tune.MainActivity
import com.pocket.tune.PocketTuneApp
import com.pocket.tune.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Protects an in-memory, user-initiated scan briefly while the scanner app is visible. */
class QqScanForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.qq_scan_foreground_title), NotificationManager.IMPORTANCE_LOW)
                    .apply { setShowBadge(false) }
            )
        }
        val returnToApp = PendingIntent.getActivity(
            this, NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_playlist)
            .setContentTitle(getString(R.string.qq_scan_foreground_title))
            .setContentText(getString(R.string.qq_scan_foreground_text))
            .setContentIntent(returnToApp)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        val promoted = runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess
        if (!promoted) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        watcher?.cancel()
        watcher = scope.launch {
            val app = application as? PocketTuneApp
            if (app != null) {
                // Stop on confirmed save, failure, cancellation, or before Android's ~3 min limit.
                withTimeoutOrNull(SHORT_PROTECTION_MS) {
                    app.authManager.authStatus.first { !it.isQqScanInProgress() }
                }
            }
            stopSelfResult(startId)
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) { stopSelfResult(startId) }
    override fun onTimeout(startId: Int, fgsType: Int) { stopSelfResult(startId) }

    override fun onDestroy() {
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "qq_scan_in_progress"
        private const val NOTIFICATION_ID = 7102
        private const val SHORT_PROTECTION_MS = 165_000L

        fun start(context: Context) {
            if (context !is PocketTuneApp || !context.hasVisibleActivity) return
            // Background service starts may be denied by Android; the existing foreground UI can still log in.
            runCatching { ContextCompat.startForegroundService(context, Intent(context, QqScanForegroundService::class.java)) }
        }
    }
}
