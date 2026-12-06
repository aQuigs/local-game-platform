package com.sqftware.gamenight.presence

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import com.sqftware.gamenight.MainActivity
import com.sqftware.gamenight.Presence
import com.sqftware.gamenight.R
import com.sqftware.gamenight.Stay
import com.sqftware.gamenight.wordsFor

private const val TAG = "TableService"
private const val CHANNEL = "table"
private const val NOTICE = 1
private const val SAID = "said"

/**
 * Stays at a table the way Android allows: by running [TableService] in the foreground for as long as anything keeps
 * the app at one. A stay begins with a touch on the app's own screen, which is also the only time Android lets such a
 * service start.
 */
class ServicePresence(private val context: Context) : Presence {
    private val service = Intent(context, TableService::class.java)

    override suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T {
        keep(stay)

        try {
            return atTheTable()
        } finally {
            release()
        }
    }

    private fun keep(stay: Stay) = synchronized(Companion) {
        try {
            context.startService(Intent(service).putExtra(SAID, said(stay)))
        } catch (hidden: IllegalStateException) {
            // Android starts no service for an app that is out of sight. The table then lasts only while the app is
            // looked at, as it would with no service at all.
            Log.w(TAG, "The table is not kept while the app is out of sight", hidden)
        }

        // Last, so that nothing is counted that is not also released
        held++
    }

    private fun release() = synchronized(Companion) {
        if (--held == 0) {
            context.stopService(service)
        }
    }

    private fun said(stay: Stay): String = when (stay) {
        is Stay.Hosting -> context.getString(R.string.presence_hosting, stay.game)
        is Stay.Visiting -> context.getString(R.string.presence_visiting, context.resources.wordsFor(stay.table).table)
    }

    private companion object {
        // Counted for the whole app, as the one service is. A table that is still saying goodbye, after the screen it
        // was on has gone, must not take the service from under the table its player opens next.
        var held = 0
    }
}

/**
 * What keeps the app on the network and running while it is at a table and out of sight. It owns no table: it only
 * runs, in the foreground, where the device shows its user that the app is still at work.
 */
class TableService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()

        // Low, so that sitting down at a table makes no sound and nothing pops up
        val channel = NotificationChannel(CHANNEL, getString(R.string.presence_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startForeground(NOTICE, notice(intent?.getStringExtra(SAID).orEmpty()), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } catch (refused: RuntimeException) {
            // Android refuses an app that went out of sight in the instant since it asked, and one that no longer
            // holds what this kind of service needs. A service that is not in the foreground keeps nothing, so it
            // does not stay.
            Log.e(TAG, "The table is not kept while the app is out of sight", refused)
            stopSelf()
        }

        // Not brought back if the app is stopped: its table went with it
        return START_NOT_STICKY
    }

    private fun notice(said: String): Notification {
        // The screen as it was left, whatever it shows, and never a second one on top of it
        val back = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_table_notice)
            // The whole of it: Android heads every notice with the app's name
            .setContentTitle(said)
            .setContentIntent(PendingIntent.getActivity(this, 0, back, PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            // At once: Android otherwise holds a service's notice back for its first ten seconds
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
